import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/**
 * Audit actual intermediary bytecode across mods without initializing Minecraft.
 * Prefix a JAR argument with '!' to audit all classes inside it (and its nested JARs).
 * Classpath precedence follows argument order (first definition wins).
 */
public class Linkage {
    static final Map<String, ClassNode> definitions = new HashMap<>();
    static final Map<String, String> definedBy = new HashMap<>();
    static final Map<String, Set<String>> injectedInterfaces = new HashMap<>();
    static final List<ClassNode> consumers = new ArrayList<>();
    static final Set<String> consumerSources = new HashSet<>();
    static final Set<String> duplicates = new TreeSet<>();
    static final Set<String> errors = new TreeSet<>();
    static final Set<String> optionalRefs = new TreeSet<>();
    static final Map<String, ClassNode> runtimeCache = new HashMap<>();
    static final Set<String> missingRuntime = new HashSet<>();

    static final Pattern INJECTED_BLOCK = Pattern.compile(
            "\"injected_interfaces\"\\s*:\\s*\\{([^}]*)\\}", Pattern.DOTALL);
    static final Pattern INJECTED_ENTRY = Pattern.compile(
            "\"([^\"]+)\"\\s*:\\s*\\[([^\\]]*)\\]", Pattern.DOTALL);
    static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");

    static void parseInjectedInterfaces(String modJson) {
        Matcher block = INJECTED_BLOCK.matcher(modJson);
        if (!block.find()) return;
        Matcher entry = INJECTED_ENTRY.matcher(block.group(1));
        while (entry.find()) {
            String target = entry.group(1);
            Matcher iface = QUOTED.matcher(entry.group(2));
            while (iface.find()) {
                injectedInterfaces.computeIfAbsent(target, k -> new LinkedHashSet<>()).add(iface.group(1));
            }
        }
    }

    static final Set<String> MOD_IDS = Set.of("aeronautics", "simulated", "offroad", "sable");
    static final Pattern MOD_ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    static String parseModId(String modJson) {
        Matcher m = MOD_ID_PATTERN.matcher(modJson);
        return m.find() ? m.group(1) : "";
    }

    static void loadZip(byte[] data, String source, boolean isConsumer) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (!e.isDirectory()) entries.put(e.getName(), zis.readAllBytes());
            }
        }
        String modId = "";
        if (entries.containsKey("fabric.mod.json")) {
            String modJson = new String(entries.get("fabric.mod.json"), java.nio.charset.StandardCharsets.UTF_8);
            parseInjectedInterfaces(modJson);
            modId = parseModId(modJson);
        }
        boolean auditThisJar = isConsumer && (MOD_IDS.contains(modId) || modId.isEmpty());
        if (auditThisJar) consumerSources.add(source);
        for (var entry : entries.entrySet()) {
            String name = entry.getKey();
            byte[] bytes = entry.getValue();
            if (name.endsWith(".jar") && name.startsWith("META-INF/jars/")) {
                loadZip(bytes, source + "!/" + name.substring("META-INF/jars/".length()), isConsumer);
            } else if (name.endsWith(".class") && !name.startsWith("META-INF/") && !name.equals("module-info.class")) {
                ClassNode cn = new ClassNode();
                new ClassReader(bytes).accept(cn, 0);
                String prev = definedBy.get(cn.name);
                if (prev != null) {
                    if (auditThisJar || consumerSources.contains(prev)) {
                        duplicates.add("duplicate " + cn.name + " first=" + prev + " second=" + source);
                    }
                } else {
                    definitions.put(cn.name, cn);
                    definedBy.put(cn.name, source);
                }
                if (auditThisJar) {
                    consumers.add(cn);
                }
            }
        }
    }

    static ClassNode resolve(String internalName) {
        if (internalName == null) return null;
        if (internalName.startsWith("[")) {
            return resolve("java/lang/Object");
        }
        ClassNode cn = definitions.get(internalName);
        if (cn != null) return cn;
        cn = runtimeCache.get(internalName);
        if (cn != null) return cn;
        if (missingRuntime.contains(internalName)) return null;
        try (InputStream in = Linkage.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            if (in != null) {
                ClassNode loaded = new ClassNode();
                new ClassReader(in.readAllBytes()).accept(loaded, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                runtimeCache.put(internalName, loaded);
                return loaded;
            }
        } catch (IOException ignored) {
        }
        missingRuntime.add(internalName);
        return null;
    }

    static boolean isOptionalClass(String name) {
        return name.startsWith("foundry/veil/")
                || name.startsWith("mezz/jei/")
                || name.startsWith("dan200/computercraft/")
                || name.startsWith("net/caffeinemc/mods/sodium/")
                || name.startsWith("net/irisshaders/")
                || name.startsWith("com/chaosthedude/explorerscompass/")
                || name.startsWith("com/chaosthedude/naturescompass/")
                || name.startsWith("ca/spottedleaf/moonrise/")
                || name.startsWith("ca/spottedleaf/starlight/")
                || name.startsWith("com/ishland/")
                || name.startsWith("com/google/common/annotations/")
                || name.startsWith("org/jetbrains/annotations/")
                || name.startsWith("javax/annotation/")
                || name.startsWith("org/jspecify/");
    }

    static boolean isOptionalCaller(String caller) {
        return caller.contains("/compat/")
                || caller.contains("/sodium/")
                || caller.contains("/iris/")
                || caller.contains("/jei/")
                || caller.contains("/cc/")
                || caller.contains("/computercraft/")
                || caller.contains("/datagen/")
                || caller.startsWith("io/github/fabricators_of_create/porting_lib/");
    }

    static void record(String msg, String targetClass, String caller) {
        if (isOptionalClass(targetClass) || isOptionalCaller(caller)) {
            optionalRefs.add(msg);
        } else {
            errors.add(msg);
        }
    }

    static boolean isMixin(ClassNode cn) {
        if (cn.invisibleAnnotations != null) {
            for (AnnotationNode a : cn.invisibleAnnotations) {
                if ("Lorg/spongepowered/asm/mixin/Mixin;".equals(a.desc)) return true;
            }
        }
        return false;
    }

    static Boolean findField(String owner, String name, String desc, Set<String> visited) {
        if (owner == null || !visited.add(owner)) return null;
        ClassNode cn = resolve(owner);
        if (cn == null) return null;
        if (cn.fields != null) {
            for (FieldNode fn : cn.fields) {
                if (fn.name.equals(name) && fn.desc.equals(desc)) {
                    return (fn.access & Opcodes.ACC_STATIC) != 0;
                }
            }
        }
        if (cn.interfaces != null) {
            for (String iface : cn.interfaces) {
                Boolean r = findField(iface, name, desc, visited);
                if (r != null) return r;
            }
        }
        Set<String> extra = injectedInterfaces.get(owner);
        if (extra != null) {
            for (String iface : extra) {
                Boolean r = findField(iface, name, desc, visited);
                if (r != null) return r;
            }
        }
        return findField(cn.superName, name, desc, visited);
    }

    static Boolean findMethod(String owner, String name, String desc, Set<String> visited) {
        if (owner == null || !visited.add(owner)) return null;
        if (owner.startsWith("[")) {
            if ("clone".equals(name) && "()Ljava/lang/Object;".equals(desc)) return Boolean.FALSE;
            return findMethod("java/lang/Object", name, desc, visited);
        }
        ClassNode cn = resolve(owner);
        if (cn == null) return null;
        if (cn.methods != null) {
            for (MethodNode mn : cn.methods) {
                if (mn.name.equals(name) && (mn.desc.equals(desc) || isSignaturePolymorphic(owner, mn))) {
                    return (mn.access & Opcodes.ACC_STATIC) != 0;
                }
            }
        }
        if (cn.interfaces != null) {
            for (String iface : cn.interfaces) {
                Boolean r = findMethod(iface, name, desc, visited);
                if (r != null) return r;
            }
        }
        Set<String> extra = injectedInterfaces.get(owner);
        if (extra != null) {
            for (String iface : extra) {
                Boolean r = findMethod(iface, name, desc, visited);
                if (r != null) return r;
            }
        }
        return findMethod(cn.superName, name, desc, visited);
    }

    static boolean isSignaturePolymorphic(String owner, MethodNode mn) {
        if (!"java/lang/invoke/MethodHandle".equals(owner) && !"java/lang/invoke/VarHandle".equals(owner)) {
            return false;
        }
        return (mn.access & Opcodes.ACC_NATIVE) != 0 && (mn.access & Opcodes.ACC_VARARGS) != 0;
    }

    static void collectAbstractMethods(String owner, Map<String, String> needed, Set<String> visited) {
        if (owner == null || !visited.add(owner)) return;
        ClassNode cn = resolve(owner);
        if (cn == null) return;
        if (cn.methods != null) {
            for (MethodNode mn : cn.methods) {
                if ((mn.access & Opcodes.ACC_ABSTRACT) != 0 && (mn.access & Opcodes.ACC_STATIC) == 0) {
                    needed.putIfAbsent(mn.name + mn.desc, owner);
                }
            }
        }
        if (cn.interfaces != null) {
            for (String iface : cn.interfaces) collectAbstractMethods(iface, needed, visited);
        }
        if (cn.superName != null) collectAbstractMethods(cn.superName, needed, visited);
    }

    static boolean hasConcreteMethod(String owner, String nameAndDesc, Set<String> visited) {
        if (owner == null || !visited.add(owner)) return false;
        ClassNode cn = resolve(owner);
        if (cn == null) return true; // external unresolved class, don't false-positive
        if (cn.methods != null) {
            for (MethodNode mn : cn.methods) {
                if ((mn.name + mn.desc).equals(nameAndDesc)
                        && (mn.access & Opcodes.ACC_ABSTRACT) == 0
                        && (mn.access & Opcodes.ACC_STATIC) == 0) {
                    return true;
                }
            }
        }
        if (hasConcreteMethod(cn.superName, nameAndDesc, visited)) return true;
        if (cn.interfaces != null) {
            for (String iface : cn.interfaces) {
                if (hasConcreteMethod(iface, nameAndDesc, visited)) return true;
            }
        }
        return false;
    }

    static void audit(ClassNode cn) {
        boolean mixin = isMixin(cn);
        if (cn.superName != null && resolve(cn.superName) == null) {
            record("class " + cn.superName + " (super) in " + cn.name, cn.superName, cn.name);
        }
        if (cn.interfaces != null) {
            for (String iface : cn.interfaces) {
                if (resolve(iface) == null) {
                    record("class " + iface + " (iface) in " + cn.name, iface, cn.name);
                }
            }
        }
        if (!mixin && (cn.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE)) == 0) {
            Map<String, String> needed = new LinkedHashMap<>();
            collectAbstractMethods(cn.name, needed, new HashSet<>());
            for (var entry : needed.entrySet()) {
                if (!hasConcreteMethod(cn.name, entry.getKey(), new HashSet<>())) {
                    record("unimplemented " + entry.getValue() + "." + entry.getKey() + " in " + cn.name,
                            entry.getValue(), cn.name);
                }
            }
        }
        if (cn.methods == null) return;
        for (MethodNode mn : cn.methods) {
            if (mn.instructions == null) continue;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof TypeInsnNode t) {
                    String target = unwrapArray(t.desc);
                    if (target != null && resolve(target) == null) {
                        record("class " + target + " in " + cn.name, target, cn.name);
                    }
                } else if (insn instanceof FieldInsnNode f) {
                    if (resolve(f.owner) == null) {
                        record("class " + f.owner + " in " + cn.name, f.owner, cn.name);
                        continue;
                    }
                    Boolean isStatic = findField(f.owner, f.name, f.desc, new HashSet<>());
                    if (isStatic == null) {
                        if (!mixin) {
                            record("missing " + f.owner + "." + f.name + ":" + f.desc + " in " + cn.name, f.owner, cn.name);
                        }
                    } else {
                        boolean wantStatic = f.getOpcode() == Opcodes.GETSTATIC || f.getOpcode() == Opcodes.PUTSTATIC;
                        if (wantStatic != isStatic) {
                            record("static " + f.owner + "." + f.name + ":" + f.desc + " in " + cn.name, f.owner, cn.name);
                        }
                    }
                } else if (insn instanceof MethodInsnNode m) {
                    String owner = m.owner.startsWith("[") ? "java/lang/Object" : m.owner;
                    if (resolve(owner) == null) {
                        record("class " + owner + " in " + cn.name, owner, cn.name);
                        continue;
                    }
                    Boolean isStatic = findMethod(m.owner, m.name, m.desc, new HashSet<>());
                    if (isStatic == null) {
                        // Mixin @Shadow/@Unique/accessor methods or mixin-injected methods on targets
                        if (!mixin && !m.name.startsWith("shadow$")) {
                            record("missing " + m.owner + "." + m.name + m.desc + " in " + cn.name, owner, cn.name);
                        }
                    } else {
                        boolean wantStatic = m.getOpcode() == Opcodes.INVOKESTATIC;
                        if (wantStatic != isStatic) {
                            record("static " + m.owner + "." + m.name + m.desc + " in " + cn.name, owner, cn.name);
                        }
                    }
                }
            }
        }
    }

    static String unwrapArray(String desc) {
        if (!desc.startsWith("[")) return desc;
        int i = 0;
        while (i < desc.length() && desc.charAt(i) == '[') i++;
        if (i < desc.length() && desc.charAt(i) == 'L' && desc.endsWith(";")) {
            return desc.substring(i + 1, desc.length() - 1);
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        for (String arg : args) {
            boolean isConsumer = arg.startsWith("!");
            Path p = Path.of(isConsumer ? arg.substring(1) : arg);
            loadZip(Files.readAllBytes(p), p.getFileName().toString(), isConsumer);
        }
        for (ClassNode cn : consumers) {
            audit(cn);
        }
        System.out.println("Loaded classes=" + definitions.size()
                + " audited=" + consumers.size()
                + " duplicates=" + duplicates.size()
                + " errors=" + errors.size()
                + " optional=" + optionalRefs.size());
        for (String d : duplicates) System.out.println(d);
        for (String e : errors) System.out.println(e);
        if (Boolean.getBoolean("linkage.verbose")) {
            for (String o : optionalRefs) System.out.println("optional " + o);
        }
        if (!duplicates.isEmpty() || !errors.isEmpty()) {
            System.exit(1);
        }
    }
}
