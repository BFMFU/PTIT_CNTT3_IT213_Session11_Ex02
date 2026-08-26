package com.baitap.model;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public record TraceMetadata(
        String department,
        Environment environment,
        String userId,
        String sessionId,
        String model,
        BigDecimal estimatedCost
) {

    public enum Environment {
        /** Môi trường phát triển cục bộ. Chi phí token KHÔNG tính vào budget production. */
        DEV("dev"),
        /** Môi trường kiểm thử tích hợp. Chi phí được theo dõi nhưng báo cáo riêng. */
        STAGING("staging"),
        /** Môi trường sản xuất thực tế. Chi phí token được tính vào chi phí vận hành. */
        PROD("prod");

        private final String value;

        Environment(String value) {
            this.value = value;
        }

        /** Trả về giá trị chuỗi để serialize vào JSON/YAML. */
        public String getValue() {
            return value;
        }

        @Override
        public String toString() {
            return value;
        }
    }

    /** Singleton ObjectMapper được tái sử dụng (thread-safe) để serialize sang JSON. */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("department",     department);
        map.put("environment",    environment.getValue());
        map.put("user_id",        userId);
        map.put("session_id",     sessionId);
        map.put("model",          model);
        map.put("estimated_cost", estimatedCost != null ? estimatedCost.toPlainString() : "0.00000000");
        return map;
    }

    public String toJson() {
        try {
            return OBJECT_MAPPER.writeValueAsString(toMap());
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Không thể serialize TraceMetadata sang JSON: " + e.getMessage(), e);
        }
    }
}
