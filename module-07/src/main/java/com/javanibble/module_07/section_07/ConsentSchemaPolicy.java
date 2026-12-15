package com.javanibble.module_07.section_07;

import java.util.List;

import org.apache.avro.Schema;
import org.apache.avro.SchemaValidationException;
import org.apache.avro.SchemaValidator;
import org.apache.avro.SchemaValidatorBuilder;

/**
 * Module 7.7 – compatibility policies.
 * <p>
 * The policy decides who upgrades first. A schema registry checks every new
 * version against the policy before accepting it:
 * <table>
 *   <caption>Policies</caption>
 *   <tr><th>Policy</th><th>The new schema…</th><th>So upgrade first</th><th>Strategy</th></tr>
 *   <tr><td>Backward</td><td>can read old data</td><td>readers</td><td>{@code canReadStrategy()}</td></tr>
 *   <tr><td>Forward</td><td>can be read by old readers</td><td>writers</td><td>{@code canBeReadStrategy()}</td></tr>
 *   <tr><td>Full</td><td>both</td><td>either</td><td>{@code mutualReadStrategy()}</td></tr>
 * </table>
 * Each policy checks either the latest version only ({@code validateLatest()})
 * or every version ({@code validateAll()}); registries call the second kind
 * <em>transitive</em>. Checking only the latest version lets a series of
 * individually safe steps drift away from old data that is still stored.
 * <p>
 * {@link SchemaValidator#validate(Schema, Iterable)} expects the existing
 * schemas newest first. This class takes them oldest first, the order they
 * were released in, and reverses them.
 */
public final class ConsentSchemaPolicy {

    /** The six policies that schema registries commonly offer. */
    public enum Policy {
        BACKWARD, BACKWARD_TRANSITIVE, FORWARD, FORWARD_TRANSITIVE, FULL, FULL_TRANSITIVE
    }

    /** Builds Avro's validator for a policy. */
    public static SchemaValidator validator(Policy policy) {
        SchemaValidatorBuilder builder = switch (policy) {
            case BACKWARD, BACKWARD_TRANSITIVE -> new SchemaValidatorBuilder().canReadStrategy();
            case FORWARD, FORWARD_TRANSITIVE -> new SchemaValidatorBuilder().canBeReadStrategy();
            case FULL, FULL_TRANSITIVE -> new SchemaValidatorBuilder().mutualReadStrategy();
        };
        return switch (policy) {
            case BACKWARD, FORWARD, FULL -> builder.validateLatest();
            case BACKWARD_TRANSITIVE, FORWARD_TRANSITIVE, FULL_TRANSITIVE -> builder.validateAll();
        };
    }

    /** Throws if the policy rejects the candidate; {@code history} is oldest first. */
    public void validate(Policy policy, Schema candidate, List<Schema> history) throws SchemaValidationException {
        validator(policy).validate(candidate, history.reversed());
    }

    /** Whether the policy accepts the candidate; {@code history} is oldest first. */
    public boolean allows(Policy policy, Schema candidate, List<Schema> history) {
        try {
            validate(policy, candidate, history);
            return true;
        } catch (SchemaValidationException e) {
            return false;
        }
    }
}
