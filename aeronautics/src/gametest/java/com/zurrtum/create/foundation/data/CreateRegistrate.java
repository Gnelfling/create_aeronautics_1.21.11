package com.zurrtum.create.foundation.data;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/** Deliberately incompatible test-only CreateRegistrate mirroring Steam 'n' Rails's class conflict. */
public class CreateRegistrate {
    public Object defaultCreativeTab(ResourceKey<CreativeModeTab> key) {
        return this;
    }

    public static String fixture() {
        return "conflicting-create-registrate";
    }
}
