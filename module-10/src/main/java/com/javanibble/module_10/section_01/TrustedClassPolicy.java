package com.javanibble.module_10.section_01;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.Callable;

import com.javanibble.tokens.TokenAction;
import com.javanibble.tokens.TokenEvent;
import com.javanibble.tokens.TokenType;

import org.apache.avro.Schema;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.specific.SpecificData;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.util.ClassSecurityValidator;
import org.apache.avro.util.ClassSecurityValidator.ClassSecurityPredicate;

/**
 * Module 10.1 – trusted classes.
 * <p>
 * A schema can name a class to load. With the specific and reflect data
 * models, a string field such as
 * <pre>{"type": "string", "java-class": "java.io.File"}</pre>
 * makes the reader call {@code new File(value)}, and a record or enum name makes
 * it load the class of that name. When the schema comes with the data, as in
 * a container file's header, an attacker chooses the class: any class with a
 * constructor that takes a {@code String} can be created, with whatever that
 * constructor does. The generic model never loads such classes.
 * <p>
 * In Avro 1.12.2 every such class must pass {@link ClassSecurityValidator}:
 * <ul>
 *   <li>{@code DEFAULT_TRUSTED_CLASSES}: {@code String}, the boxed primitives,
 *       {@code BigDecimal} and a few others;</li>
 *   <li>{@code SYSTEM_PROPERTIES}: the classes and packages named in
 *       {@code org.apache.avro.SERIALIZABLE_CLASSES} and
 *       {@code org.apache.avro.SERIALIZABLE_PACKAGES}, read once at start-up.
 *       This repository's parent POM trusts the package {@code com.javanibble}.
 *       The value {@code *} trusts every package, which removes the protection.</li>
 * </ul>
 * The validator is global to the JVM. {@link #withPolicy} replaces it for the
 * duration of an action, which this section's tests use to compare policies.
 * Every read here uses a new {@link SpecificData}, because the shared instance
 * caches classes it has resolved.
 */
public final class TrustedClassPolicy {

    /** What {@code SERIALIZABLE_PACKAGES=*} amounts to: every class is trusted. */
    public static final ClassSecurityPredicate TRUST_EVERYTHING = clazz -> true;

    /** Avro's default classes plus exactly the token domain's generated classes, and nothing else. */
    public static ClassSecurityPredicate tokenClassesOnly() {
        return ClassSecurityValidator.composite(
            ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES,
            ClassSecurityValidator.builder().add(TokenEvent.class).add(TokenAction.class).add(TokenType.class).build());
    }

    /** Runs an action with another global policy, then restores the previous one. */
    public static synchronized <T> T withPolicy(ClassSecurityPredicate policy, Callable<T> action) throws Exception {
        ClassSecurityPredicate previous = ClassSecurityValidator.getGlobal();
        ClassSecurityValidator.setGlobal(policy);
        try {
            return action.call();
        } finally {
            ClassSecurityValidator.setGlobal(previous);
        }
    }

    /**
     * Reads data with the schema that came with it, as a container file reader
     * does with the schema in the file's header.
     */
    public Object readWithSchemaFromInput(Schema schemaFromInput, byte[] data) {
        try {
            return new SpecificDatumReader<>(schemaFromInput, schemaFromInput, new SpecificData())
                .read(null, DecoderFactory.get().binaryDecoder(data, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads a token event into the generated class. */
    public TokenEvent readTokenEvent(byte[] data) {
        try {
            return new SpecificDatumReader<TokenEvent>(TokenEvent.getClassSchema(), TokenEvent.getClassSchema(),
                new SpecificData()).read(null, DecoderFactory.get().binaryDecoder(data, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
