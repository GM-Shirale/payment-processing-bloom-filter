package com.example.payment.bloomfilter;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.atomic.AtomicLongArray;

/**
 * Thread-safe Bloom Filter using SHA-256-derived double hashing.
 * False positives are possible; false negatives are not expected after a successful add.
 */
public final class BloomFilter {
    private final int bitArraySize;
    private final int numberOfHashFunctions;
    private final AtomicLongArray words;

    public BloomFilter(int bitArraySize, int numberOfHashFunctions) {
        if (bitArraySize <= 0) throw new IllegalArgumentException("bitArraySize must be positive");
        if (numberOfHashFunctions <= 0) throw new IllegalArgumentException("numberOfHashFunctions must be positive");
        this.bitArraySize = bitArraySize;
        this.numberOfHashFunctions = numberOfHashFunctions;
        this.words = new AtomicLongArray((bitArraySize + 63) >>> 6);
    }

    public void add(String value) {
        validate(value);
        long[] hashes = hash(value);
        for (int i = 0; i < numberOfHashFunctions; i++) {
            int index = indexFor(hashes[0] + i * hashes[1]);
            int wordIndex = index >>> 6;
            long mask = 1L << (index & 63);
            words.getAndUpdate(wordIndex, current -> current | mask);
        }
    }

    public boolean mightContain(String value) {
        validate(value);
        long[] hashes = hash(value);
        for (int i = 0; i < numberOfHashFunctions; i++) {
            int index = indexFor(hashes[0] + i * hashes[1]);
            long mask = 1L << (index & 63);
            if ((words.get(index >>> 6) & mask) == 0L) return false;
        }
        return true;
    }

    private int indexFor(long hash) {
        return (int) Long.remainderUnsigned(hash, bitArraySize);
    }

    private long[] hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.wrap(digest);
            long first = buffer.getLong();
            long second = buffer.getLong();
            // An odd non-zero step helps avoid a degenerate sequence.
            second |= 1L;
            return new long[]{first, second};
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private void validate(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("value must not be null or blank");
        }
    }

    public int getBitArraySize() { return bitArraySize; }
    public int getNumberOfHashFunctions() { return numberOfHashFunctions; }
    public int getAllocatedBytes() { return words.length() * Long.BYTES; }
}
