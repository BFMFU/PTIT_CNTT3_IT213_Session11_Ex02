package com.baitap.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public class LlmCostCalculator {

    private static final BigDecimal TOKENS_PER_UNIT = new BigDecimal("1000000");

    private static final BigDecimal GEMINI_25_FLASH_INPUT_PRICE  = new BigDecimal("0.075");
    private static final BigDecimal GEMINI_25_FLASH_OUTPUT_PRICE = new BigDecimal("0.300");

    private static final BigDecimal GPT4O_INPUT_PRICE  = new BigDecimal("5.00");
    private static final BigDecimal GPT4O_OUTPUT_PRICE = new BigDecimal("15.00");

    private static final MathContext CALCULATION_CONTEXT = new MathContext(20, RoundingMode.HALF_UP);

    public static final String MODEL_GEMINI_25_FLASH = "google/gemini-2.5-flash";

    public static final String MODEL_GPT4O = "openai/gpt-4o";

    // Ngăn chặn khởi tạo instance
    private LlmCostCalculator() {}

    public static BigDecimal calculateCost(long inputTokens, long outputTokens, String model) {
        if (inputTokens < 0 || outputTokens < 0) {
            throw new IllegalArgumentException(
                "Số lượng token không được phép âm: inputTokens=" + inputTokens + ", outputTokens=" + outputTokens
            );
        }

        BigDecimal inputPrice;
        BigDecimal outputPrice;

        switch (model) {
            case MODEL_GEMINI_25_FLASH -> {
                inputPrice  = GEMINI_25_FLASH_INPUT_PRICE;
                outputPrice = GEMINI_25_FLASH_OUTPUT_PRICE;
            }
            case MODEL_GPT4O -> {
                inputPrice  = GPT4O_INPUT_PRICE;
                outputPrice = GPT4O_OUTPUT_PRICE;
            }
            default -> throw new IllegalArgumentException(
                "Mô hình LLM không được hỗ trợ: '" + model + "'. " +
                "Các mô hình được hỗ trợ: " + MODEL_GEMINI_25_FLASH + ", " + MODEL_GPT4O
            );
        }

        // Chuyển đổi số lượng token sang BigDecimal để tính toán
        BigDecimal bdInputTokens  = BigDecimal.valueOf(inputTokens);
        BigDecimal bdOutputTokens = BigDecimal.valueOf(outputTokens);

        // Chi phí Input: (inputTokens / 1,000,000) * inputPricePerMillion
        BigDecimal inputCost = bdInputTokens
                .divide(TOKENS_PER_UNIT, CALCULATION_CONTEXT)
                .multiply(inputPrice, CALCULATION_CONTEXT);

        // Chi phí Output: (outputTokens / 1,000,000) * outputPricePerMillion
        BigDecimal outputCost = bdOutputTokens
                .divide(TOKENS_PER_UNIT, CALCULATION_CONTEXT)
                .multiply(outputPrice, CALCULATION_CONTEXT);

        // Tổng chi phí với scale=8 và làm tròn HALF_UP
        return inputCost.add(outputCost).setScale(8, RoundingMode.HALF_UP);
    }

    public static String formatCost(BigDecimal cost) {
        if (cost == null) {
            throw new IllegalArgumentException("Giá trị chi phí không được phép null");
        }
        // Đặt scale=8 với HALF_UP để tránh làm thay đổi giá trị gốc
        BigDecimal scaled = cost.setScale(8, RoundingMode.HALF_UP);
        return "$" + scaled.toPlainString();
    }
}
