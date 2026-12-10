package com.example.payment.bloomfilter;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class BloomFilterTest {
    @Test void insertedValueMightBePresent() {
        BloomFilter filter = new BloomFilter(10_000, 5);
        filter.add("TXN-100");
        assertTrue(filter.mightContain("TXN-100"));
    }
    @Test void absentValueIsDefinitelyAbsentWhenOneOfItsBitsIsClear() {
        BloomFilter filter = new BloomFilter(1_000_000, 7);
        filter.add("TXN-100");
        assertFalse(filter.mightContain("TXN-ABSENT"));
    }
    @Test void duplicateAndMultipleInsertionsAreSafe() {
        BloomFilter filter = new BloomFilter(20_000, 6);
        filter.add("A"); filter.add("A"); filter.add("B"); filter.add("C");
        assertTrue(filter.mightContain("A"));
        assertTrue(filter.mightContain("B"));
        assertTrue(filter.mightContain("C"));
    }
    @Test void nullAndBlankValuesAreRejected() {
        BloomFilter filter = new BloomFilter(128, 3);
        assertThrows(IllegalArgumentException.class, () -> filter.add(null));
        assertThrows(IllegalArgumentException.class, () -> filter.mightContain(null));
        assertThrows(IllegalArgumentException.class, () -> filter.add("  "));
        assertThrows(IllegalArgumentException.class, () -> filter.mightContain(""));
    }
    @Test void falsePositiveCanOccurWithOneBitFilter() {
        BloomFilter filter = new BloomFilter(1, 1);
        filter.add("known");
        assertTrue(filter.mightContain("not-inserted"), "A one-bit filter necessarily demonstrates a false positive");
    }
    @Test void constructorRejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new BloomFilter(0, 2));
        assertThrows(IllegalArgumentException.class, () -> new BloomFilter(10, 0));
    }
    @Test void concurrentAddsDoNotLoseSetBits() throws InterruptedException {
        BloomFilter filter = new BloomFilter(200_000, 7);
        int count = 500;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < count; i++) {
            final String value = "TXN-" + i;
            pool.submit(() -> { start.await(); filter.add(value); return null; });
        }
        start.countDown();
        pool.shutdown();
        while (!pool.isTerminated()) Thread.sleep(5);
        for (int i = 0; i < count; i++) assertTrue(filter.mightContain("TXN-" + i));
    }
}
