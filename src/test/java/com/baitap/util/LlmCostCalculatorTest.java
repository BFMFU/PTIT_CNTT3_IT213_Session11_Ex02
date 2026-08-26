package com.baitap.util;

import com.baitap.model.TraceMetadata;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Map;

import static com.baitap.util.LlmCostCalculator.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit Test cho {@link LlmCostCalculator} - Kiểm thử tính toán chi phí LLM.
 *
 * <h3>Bảng giá mô hình gemini-2.5-flash (OpenRouter):</h3>
 * <ul>
 *   <li>Input:  $0.075 / 1,000,000 tokens</li>
 *   <li>Output: $0.300 / 1,000,000 tokens</li>
 * </ul>
 *
 * <h3>Quy trình tính thủ công cho Test Case 1 (input=15000, output=1200):</h3>
 * <pre>
 *   inputCost  = (15000  / 1,000,000) * 0.075 = 0.015 * 0.075 = 0.0011250
 *   outputCost = (1200   / 1,000,000) * 0.300 = 0.0012 * 0.300 = 0.0003600
 *   totalCost  = 0.0011250 + 0.0003600        = 0.0014850
 *   => Kết quả mong đợi: 0.00148500 (scale=8)
 * </pre>
 *
 * <h3>Quy trình tính thủ công cho Test Case 2 (input=250000, output=45000):</h3>
 * <pre>
 *   inputCost  = (250000 / 1,000,000) * 0.075 = 0.25  * 0.075 = 0.018750
 *   outputCost = (45000  / 1,000,000) * 0.300 = 0.045 * 0.300 = 0.013500
 *   totalCost  = 0.018750 + 0.013500           = 0.032250
 *   => Kết quả mong đợi: 0.03225000 (scale=8)
 * </pre>
 *
 * @author RikkeiPay Assistant Team
 */
@DisplayName("LlmCostCalculator - Kiểm thử tính chi phí Token LLM với BigDecimal")
class LlmCostCalculatorTest {

    // ==========================================
    // NHÓM TEST: Tính toán chi phí cơ bản
    // ==========================================
    @Nested
    @DisplayName("Tính toán chi phí mô hình gemini-2.5-flash")
    class GeminiCostCalculationTests {

        @Test
        @DisplayName("TC-01: input=15000, output=1200 → $0.00148500")
        void testCase_Input15000_Output1200() {
            // ARRANGE
            long inputTokens  = 15_000L;
            long outputTokens = 1_200L;
            BigDecimal expected = new BigDecimal("0.00148500");

            // ACT
            BigDecimal actual = calculateCost(inputTokens, outputTokens, MODEL_GEMINI_25_FLASH);

            // ASSERT
            assertEquals(
                expected.compareTo(actual), 0,
                () -> "Chi phí tính sai! Mong đợi: " + expected.toPlainString()
                    + " nhưng nhận được: " + actual.toPlainString()
            );

            // Kiểm tra định dạng $0.00000000
            String formatted = formatCost(actual);
            assertEquals("$0.00148500", formatted,
                "Định dạng formatCost() không khớp với chuỗi mong đợi");
        }

        @Test
        @DisplayName("TC-02: input=250000, output=45000 → $0.03225000")
        void testCase_Input250000_Output45000() {
            // ARRANGE
            long inputTokens  = 250_000L;
            long outputTokens = 45_000L;
            BigDecimal expected = new BigDecimal("0.03225000");

            // ACT
            BigDecimal actual = calculateCost(inputTokens, outputTokens, MODEL_GEMINI_25_FLASH);

            // ASSERT
            assertEquals(
                expected.compareTo(actual), 0,
                () -> "Chi phí tính sai! Mong đợi: " + expected.toPlainString()
                    + " nhưng nhận được: " + actual.toPlainString()
            );

            // Kiểm tra định dạng $0.00000000
            String formatted = formatCost(actual);
            assertEquals("$0.03225000", formatted,
                "Định dạng formatCost() không khớp với chuỗi mong đợi");
        }

        @Test
        @DisplayName("TC-03: 0 token → $0.00000000 (biên dưới)")
        void testCase_ZeroTokens() {
            BigDecimal actual = calculateCost(0L, 0L, MODEL_GEMINI_25_FLASH);
            assertEquals(0, new BigDecimal("0.00000000").compareTo(actual),
                "Chi phí cho 0 token phải bằng 0");
            assertEquals("$0.00000000", formatCost(actual));
        }

        @Test
        @DisplayName("TC-04: 1,000,000 input + 1,000,000 output → Đúng bằng giá niêm yết")
        void testCase_FullMillionTokens() {
            // 1M input * 0.075 + 1M output * 0.300 = 0.375
            BigDecimal actual = calculateCost(1_000_000L, 1_000_000L, MODEL_GEMINI_25_FLASH);
            assertEquals(0, new BigDecimal("0.37500000").compareTo(actual),
                "1M input + 1M output phải bằng đúng giá niêm yết $0.075+$0.300");
        }

        @ParameterizedTest(name = "TC-05: input={0}, output={1} → expected={2}")
        @CsvSource({
            "1000,   500,    0.00007500",   // 1K input + 500 output
            "100000, 10000,  0.01050000",   // 100K input + 10K output
            "500000, 200000, 0.09750000"    // 500K input + 200K output
        })
        @DisplayName("TC-05: Kiểm thử nhiều bộ dữ liệu với @ParameterizedTest")
        void testMultipleTokenCombinations(long inputTokens, long outputTokens, String expectedStr) {
            BigDecimal expected = new BigDecimal(expectedStr);
            BigDecimal actual   = calculateCost(inputTokens, outputTokens, MODEL_GEMINI_25_FLASH);
            assertEquals(0, expected.compareTo(actual),
                () -> "Sai kết quả với input=" + inputTokens + ", output=" + outputTokens
                    + ". Mong đợi: " + expected + ", Thực tế: " + actual);
        }
    }

    // ==========================================
    // NHÓM TEST: Kiểm tra định dạng formatCost()
    // ==========================================
    @Nested
    @DisplayName("Kiểm thử định dạng formatCost() - Audit Log Format")
    class FormatCostTests {

        @Test
        @DisplayName("TC-06: Giá trị nguyên → vẫn hiển thị 8 chữ số thập phân")
        void formatCost_IntegerValue_ShouldHave8DecimalPlaces() {
            assertEquals("$1.00000000", formatCost(new BigDecimal("1")));
        }

        @Test
        @DisplayName("TC-07: Giá trị thập phân ngắn → được pad đến 8 chữ số")
        void formatCost_ShortDecimal_ShouldBePadded() {
            assertEquals("$0.07500000", formatCost(new BigDecimal("0.075")));
        }

        @Test
        @DisplayName("TC-08: Giá trị null → ném IllegalArgumentException")
        void formatCost_NullInput_ShouldThrow() {
            assertThrows(IllegalArgumentException.class, () -> formatCost(null),
                "formatCost(null) phải ném IllegalArgumentException");
        }

        @Test
        @DisplayName("TC-09: Giá trị 0 → hiển thị $0.00000000")
        void formatCost_Zero_ShouldDisplay8Zeros() {
            assertEquals("$0.00000000", formatCost(BigDecimal.ZERO));
        }
    }

    // ==========================================
    // NHÓM TEST: Kiểm tra xử lý đầu vào hợp lệ
    // ==========================================
    @Nested
    @DisplayName("Kiểm thử xử lý đầu vào không hợp lệ")
    class ValidationTests {

        @Test
        @DisplayName("TC-10: Mô hình không hỗ trợ → ném IllegalArgumentException")
        void testUnsupportedModel_ShouldThrow() {
            assertThrows(IllegalArgumentException.class,
                () -> calculateCost(1000, 500, "unknown/model"),
                "Mô hình không hỗ trợ phải ném IllegalArgumentException");
        }

        @Test
        @DisplayName("TC-11: Token âm → ném IllegalArgumentException")
        void testNegativeTokens_ShouldThrow() {
            assertThrows(IllegalArgumentException.class,
                () -> calculateCost(-1, 500, MODEL_GEMINI_25_FLASH),
                "inputTokens âm phải ném IllegalArgumentException");

            assertThrows(IllegalArgumentException.class,
                () -> calculateCost(1000, -1, MODEL_GEMINI_25_FLASH),
                "outputTokens âm phải ném IllegalArgumentException");
        }
    }

    // ==========================================
    // NHÓM TEST: TraceMetadata toMap() và toJson()
    // ==========================================
    @Nested
    @DisplayName("Kiểm thử TraceMetadata - Chuyển đổi sang Map và JSON")
    class TraceMetadataTests {

        @Test
        @DisplayName("TC-12: toMap() chứa đầy đủ 6 key-value bắt buộc")
        void testToMap_ContainsAllRequiredKeys() {
            BigDecimal cost = calculateCost(15_000L, 1_200L, MODEL_GEMINI_25_FLASH);
            TraceMetadata metadata = new TraceMetadata(
                "finance",
                TraceMetadata.Environment.PROD,
                "user_001",
                "sess_abc123",
                MODEL_GEMINI_25_FLASH,
                cost
            );

            Map<String, Object> map = metadata.toMap();

            assertAll("TraceMetadata.toMap() kiểm tra đầy đủ các key bắt buộc",
                () -> assertEquals("finance",                map.get("department")),
                () -> assertEquals("prod",                   map.get("environment")),
                () -> assertEquals("user_001",               map.get("user_id")),
                () -> assertEquals("sess_abc123",            map.get("session_id")),
                () -> assertEquals(MODEL_GEMINI_25_FLASH,    map.get("model")),
                () -> assertEquals("0.00148500",             map.get("estimated_cost"))
            );
        }

        @Test
        @DisplayName("TC-13: toJson() trả về chuỗi JSON hợp lệ không null")
        void testToJson_ReturnsValidJsonString() {
            BigDecimal cost = calculateCost(250_000L, 45_000L, MODEL_GEMINI_25_FLASH);
            TraceMetadata metadata = new TraceMetadata(
                "bi-team",
                TraceMetadata.Environment.STAGING,
                "user_999",
                "sess_xyz789",
                MODEL_GEMINI_25_FLASH,
                cost
            );

            String json = metadata.toJson();

            assertNotNull(json, "toJson() không được trả về null");
            assertTrue(json.startsWith("{"), "JSON phải bắt đầu bằng '{'");
            assertTrue(json.contains("\"department\":\"bi-team\""), "JSON phải chứa department");
            assertTrue(json.contains("\"environment\":\"staging\""), "JSON phải chứa environment=staging");
            assertTrue(json.contains("\"estimated_cost\":\"0.03225000\""), "JSON phải chứa estimated_cost");
        }
    }
}
