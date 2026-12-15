package com.javanibble.module_10.section_01;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stands in for a dangerous class: anything with a {@code String} constructor
 * that does more than store the value, such as opening a file or a connection.
 * It only counts how often a schema made Avro create it.
 */
public final class CountingGadget {

    static final AtomicInteger CREATED = new AtomicInteger();

    private final String value;

    public CountingGadget(String value) {
        CREATED.incrementAndGet();
        this.value = value;
    }

    @Override
    public String toString() {
        return value;
    }
}
