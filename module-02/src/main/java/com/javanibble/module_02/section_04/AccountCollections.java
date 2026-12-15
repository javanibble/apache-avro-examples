package com.javanibble.module_02.section_04;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.javanibble.module_02.support.AvroBinary;
import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 2.4 – arrays and maps.
 * <p>
 * An array holds items of one type and a map holds values of one type. Map
 * keys are always strings, so the schema only declares the value type. To mix
 * types in one collection, make the item or value type a union, as the
 * {@code attributes} map does with {@code ["string", "long", "boolean"]}.
 * <p>
 * You can write any Java {@link List} and {@link Map}. A generic reader returns
 * a {@link GenericData.Array} and a {@link java.util.HashMap} whose keys are
 * {@link org.apache.avro.util.Utf8}, so {@code map.get("atm")} finds nothing.
 * {@link #dailyLimitInCents(GenericRecord, String)} shows a lookup that works
 * either way.
 */
public final class AccountCollections {

    public static final String RESOURCE = "/schemas/account-activity.avsc";

    private final Schema schema = Schemas.load(RESOURCE);

    public GenericRecord create(String accountNumber, List<Long> recentAmountsInCents,
                                Map<String, Long> dailyLimitsInCents, Map<String, Object> attributes) {
        GenericRecord activity = new GenericData.Record(schema);
        activity.put("accountNumber", accountNumber);
        activity.put("recentAmountsInCents", recentAmountsInCents);
        activity.put("dailyLimitsInCents", dailyLimitsInCents);
        activity.put("attributes", attributes);
        return activity;
    }

    /** Looks up a daily limit by channel, comparing keys as text so that {@code String} and {@code Utf8} keys both match. */
    public static Optional<Long> dailyLimitInCents(GenericRecord activity, String channel) {
        Map<?, ?> limits = (Map<?, ?>) activity.get("dailyLimitsInCents");
        return limits.entrySet().stream()
            .filter(entry -> entry.getKey().toString().equals(channel))
            .map(entry -> (Long) entry.getValue())
            .findFirst();
    }

    public byte[] encode(GenericRecord activity) {
        return AvroBinary.encode(schema, activity);
    }

    public GenericRecord decode(byte[] bytes) {
        return AvroBinary.decode(schema, bytes);
    }

    public Schema schema() {
        return schema;
    }
}
