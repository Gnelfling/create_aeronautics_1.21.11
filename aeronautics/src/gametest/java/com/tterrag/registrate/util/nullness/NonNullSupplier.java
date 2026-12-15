package com.tterrag.registrate.util.nullness;

/** Deliberately incompatible test-only API. No lazy(Supplier) method. */
public interface NonNullSupplier<T> extends java.util.function.Supplier<T> {
    static String fixture() { return "missing-lazy"; }
}
