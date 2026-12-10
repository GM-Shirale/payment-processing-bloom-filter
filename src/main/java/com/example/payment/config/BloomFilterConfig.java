package com.example.payment.config;

import com.example.payment.bloomfilter.BloomFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BloomFilterConfig {
    // Defaults are sized for approximately one million transaction IDs at 1% FPP.
    @Bean
    public BloomFilter bloomFilter() {
        return new BloomFilter(9_585_059, 7);
    }
}
