package com.javanibble.module_10.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.junit.jupiter.api.Test;

/**
 * Module 10.4 – reuse saves memory allocation.
 */
class ReusableTokenEventCodecTest {

    private final ReusableTokenEventCodec codec = new ReusableTokenEventCodec();
    private final byte[] first = codec.encode(TokenEvents.issued("E-1"));
    private final byte[] second = codec.encode(TokenEvents.issued("E-2"));

    @Test
    void encoderAndDecoderAreReused() {
        var encoder = codec.encoder();
        codec.decode(first);
        var decoder = codec.decoder();

        codec.encode(TokenEvents.issued("E-3"));
        codec.decode(second);

        assertSame(encoder, codec.encoder());
        assertSame(decoder, codec.decoder());
    }

    @Test
    void decodeReturnsTheSameRecordEveryTime() {
        TokenEvent a = codec.decode(first);
        TokenEvent b = codec.decode(second);

        assertSame(a, b);
    }

    @Test
    void heldRecordChangesOnTheNextRead() {
        TokenEvent held = codec.decode(first);
        assertEquals("E-1", held.getEventId());

        codec.decode(second);

        assertEquals("E-2", held.getEventId(), "the record was refilled");
    }

    @Test
    void arraysAreReusedToo() {
        List<String> scopes = codec.decode(first).getScopes();

        assertSame(scopes, codec.decode(second).getScopes());
    }

    @Test
    void copyKeepsAValue() {
        TokenEvent kept = TokenEvent.newBuilder(codec.decode(first)).build();

        codec.decode(second);

        assertEquals("E-1", kept.getEventId());
    }

    @Test
    void freshDecodeGivesANewRecord() {
        assertNotSame(codec.decodeFresh(first), codec.decodeFresh(first));
    }

    @Test
    void reuseAllocatesLess() {
        var threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().threadId();
        for (int i = 0; i < 20_000; i++) {           // Warm up, so the JIT compiler has done its work.
            codec.decode(first);
            codec.decodeFresh(first);
        }

        long start = threads.getThreadAllocatedBytes(thread);
        for (int i = 0; i < 20_000; i++) {
            codec.decode(first);
        }
        long reusing = threads.getThreadAllocatedBytes(thread) - start;
        start = threads.getThreadAllocatedBytes(thread);
        for (int i = 0; i < 20_000; i++) {
            codec.decodeFresh(first);
        }
        long fresh = threads.getThreadAllocatedBytes(thread) - start;

        assertTrue(reusing < fresh, "reusing " + reusing + " bytes, fresh " + fresh + " bytes");
    }

    @Test
    void eachThreadGetsItsOwnCodec() throws Exception {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = IntStream.range(0, 200)
                .mapToObj(i -> executor.submit(() -> {
                    ReusableTokenEventCodec mine = ReusableTokenEventCodec.forCurrentThread();
                    String id = "E-" + i;
                    return mine.decode(mine.encode(TokenEvents.issued(id))).getEventId().equals(id);
                }))
                .toList();
            for (Future<Boolean> result : results) {
                assertTrue(result.get());
            }
        }
    }
}
