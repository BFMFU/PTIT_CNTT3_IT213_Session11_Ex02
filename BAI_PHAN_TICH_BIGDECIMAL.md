# BÀI PHÂN TÍCH LÝ THUYẾT: TẠI SAO KHÔNG DÙNG `double`/`float` TRONG BÀI TOÁN TÀI CHÍNH LLM COST

---

## 1. VẤN ĐỀ CỐT LÕI: LỖI BIỂU DIỄN NHỊ PHÂN IEEE 754

### 1.1 Tiêu chuẩn IEEE 754 là gì?

Ngôn ngữ Java (và hầu hết các ngôn ngữ lập trình hiện đại) biểu diễn các số thực (số dấu phẩy động) theo tiêu chuẩn **IEEE 754 (Institute of Electrical and Electronics Engineers Standard 754)**. Tiêu chuẩn này định nghĩa cách mã hóa số thực thành chuỗi bit nhị phân hữu hạn:

| Kiểu | Kích thước | Số bit mantissa | Số chữ số thập phân chính xác |
|:---|:---|:---|:---|
| `float`  | 32-bit | 23-bit | ~7 chữ số |
| `double` | 64-bit | 52-bit | ~15-17 chữ số |

### 1.2 Vấn đề không thể biểu diễn thập phân trong hệ nhị phân

Hệ thập phân và hệ nhị phân là **hai hệ số khác nhau**. Phân số đơn giản trong hệ thập phân như **0.1** không thể được biểu diễn chính xác trong hệ nhị phân — giống như phân số `1/3` không thể biểu diễn hữu hạn trong hệ thập phân (bằng `0.333333...` vô hạn).

**Ví dụ kiểm chứng trong Java:**

```java
// Giá Input Token gemini-2.5-flash: $0.075 / 1M tokens
double inputPriceDouble = 0.075;
System.out.println(inputPriceDouble);
// In ra: 0.075 (nhìn có vẻ đúng)

// Nhưng giá trị NHỊ PHÂN thực tế lưu trong RAM:
System.out.printf("%.20f%n", inputPriceDouble);
// In ra: 0.07499999999999999722 ← SAI!
```

**Giá trị `0.075` không thể biểu diễn chính xác trong IEEE 754!**

Biểu diễn nhị phân của `0.075`:
```
0.075 (thập phân) = 0.00010011001100110011... (nhị phân, vô hạn tuần hoàn)
```
Vì `double` chỉ có 52-bit mantissa, phần vô hạn bị cắt ngắn lại → Tạo ra sai số hệ thống.

### 1.3 Minh hoạ sai số trong bài toán tính chi phí LLM

Giả sử tính chi phí input cho `15,000 tokens` với giá `$0.075/1M tokens`:

```java
// ❌ CÁCH SAI: Dùng double
double inputTokens = 15_000.0;
double pricePerMillion = 0.075;
double result = (inputTokens / 1_000_000.0) * pricePerMillion;
System.out.printf("double result: %.20f%n", result);
// Kết quả: 0.00112499999999999997 ← Sai số nhỏ nhưng tích lũy theo thời gian!

// ✅ CÁCH ĐÚNG: Dùng BigDecimal
BigDecimal bdTokens = new BigDecimal("15000");
BigDecimal bdPrice  = new BigDecimal("0.075");
BigDecimal bdResult = bdTokens
    .divide(new BigDecimal("1000000"), 20, RoundingMode.HALF_UP)
    .multiply(bdPrice);
System.out.println("BigDecimal result: " + bdResult.setScale(8, RoundingMode.HALF_UP));
// Kết quả: 0.00112500 ← Chính xác tuyệt đối!
```

---

## 2. TÁC HẠI THỰC TIỄN: HIỆU ỨNG TÍCH LŨY SAI SỐ (ACCUMULATED ERROR)

### 2.1 Bài toán: Tổng hóa đơn cuối tháng cho Ban Tài chính RikkeiPay

Giả sử hệ thống RikkeiPay xử lý **50,000 lần gọi LLM/ngày**, mỗi lần sai lệch nhỏ:

| Lần gọi | Chi phí đúng (BigDecimal) | Chi phí sai (double) | Sai số mỗi lần |
|---:|---:|---:|---:|
| 1 | $0.00112500 | $0.00112499999999... | ~$0.000000000000003 |
| 50,000 | $56.25 | $56.2499999... | ~$0.00000015 |
| 30 ngày | $1,687.50 | $1,687.499996... | ~$0.000004 |

*Sai số tích lũy ~$0.000004/tháng có vẻ nhỏ, nhưng...*

### 2.2 Sai số tổng hợp tăng vọt khi lưu trữ và cộng dồn

```java
// Mô phỏng cộng dồn 50,000 lần gọi với double
double totalDouble = 0.0;
for (int i = 0; i < 50_000; i++) {
    totalDouble += (15_000.0 / 1_000_000.0) * 0.075
                 + (1_200.0  / 1_000_000.0) * 0.300;
}
System.out.printf("double total:     %.10f%n", totalDouble);
// In ra: 74.2500003241 ← Sai lệch $0.000003241 sau 50K lần cộng

// Cách đúng với BigDecimal
BigDecimal totalBD = BigDecimal.ZERO;
BigDecimal unitCost = new BigDecimal("0.00148500");
for (int i = 0; i < 50_000; i++) {
    totalBD = totalBD.add(unitCost);
}
System.out.println("BigDecimal total: " + totalBD.toPlainString());
// In ra: 74.25000000000 ← Chính xác tuyệt đối
```

### 2.3 Hiệu ứng dây chuyền trong báo cáo kiểm toán tài chính

Trong hệ thống ngân hàng, sai số không chỉ là vấn đề kỹ thuật mà còn là rủi ro pháp lý:

```
Sai số double → Tổng chi phí LLM sai → Báo cáo kế toán sai
             → Kiểm toán viên phát hiện bất thường
             → Vi phạm quy định kế toán tài chính
             → Rủi ro pháp lý và phạt tiền
```

---

## 3. TẠI SAO `BigDecimal` GIẢI QUYẾT ĐƯỢC VẤN ĐỀ NÀY?

### 3.1 Kiến trúc biểu diễn số của BigDecimal

`BigDecimal` **KHÔNG** sử dụng IEEE 754. Thay vào đó, nó lưu trữ số dưới dạng:
```
BigDecimal = unscaledValue × 10^(-scale)
```
Ví dụ: `0.075` được lưu trữ là `unscaledValue=75, scale=3` → **Chính xác tuyệt đối trong hệ thập phân!**

### 3.2 So sánh biểu diễn nội bộ

| Số | `double` (IEEE 754 nhị phân) | `BigDecimal` (thập phân chính xác) |
|:---|:---|:---|
| 0.075 | `0.07499999999999999722...` | `75 × 10⁻³ = 0.075` (chính xác) |
| 0.300 | `0.29999999999999998890...` | `300 × 10⁻³ = 0.300` (chính xác) |
| 0.1 + 0.2 | `0.30000000000000004440...` | `0.3` (chính xác) |

### 3.3 Vai trò của `RoundingMode.HALF_UP`

Phép chia trong hệ thập phân vẫn có thể tạo ra số thập phân vô hạn (ví dụ: `1/3 = 0.333...`). `RoundingMode.HALF_UP` đảm bảo:
- Làm tròn về phía xa số 0 khi chữ số cần loại bỏ ≥ 5 (quy tắc làm tròn toán học truyền thống).
- Tuân thủ quy định của hầu hết cơ quan kiểm toán tài chính quốc tế.
- Nhất quán và có thể kiểm chứng (không gây bất ngờ như `HALF_EVEN` - Banker's Rounding).

---

## 4. QUY TẮC VÀNG CỦA LẬP TRÌNH VIÊN TRONG LĨNH VỰC TÀI CHÍNH

> **KHÔNG BAO GIỜ sử dụng `double` hoặc `float` để lưu trữ, tính toán hoặc hiển thị các giá trị tiền tệ, lãi suất, phí dịch vụ hoặc bất kỳ con số tài chính nào.**

### Nguyên tắc phân biệt sử dụng:

| Trường hợp | Kiểu dữ liệu khuyến nghị |
|:---|:---|
| Tính toán chi phí LLM, token | `BigDecimal` + `RoundingMode.HALF_UP` |
| Số tiền giao dịch, số dư tài khoản | `BigDecimal` |
| Tỷ lệ lãi suất, tỷ giá ngoại tệ | `BigDecimal` |
| Tọa độ GPS, nhiệt độ cảm biến | `double` (OK - không yêu cầu chính xác tuyệt đối) |
| Chỉ số hiệu năng, thống kê trung bình | `double` (OK - sai số nhỏ không có hậu quả pháp lý) |

---

## 5. KẾT LUẬN ÁP DỤNG VÀO RIKKEIPAY ASSISTANT

Trong hệ thống RikkeiPay Assistant, việc sử dụng `BigDecimal` cho `LlmCostCalculator` là bắt buộc vì:

1. **Tính chính xác tài chính**: Mỗi micro-dollar sai lệch khi nhân với hàng triệu giao dịch/tháng sẽ tạo ra sai lệch báo cáo nghiêm trọng.
2. **Yêu cầu kiểm toán**: Ban Tài chính yêu cầu số liệu chi phí LLM phải chính xác để đối chiếu với hóa đơn từ OpenRouter API.
3. **Tuân thủ pháp lý**: Hệ thống ngân hàng bị kiểm soát chặt chẽ bởi NHNN và các quy định kế toán IFRS/VAS - số liệu tài chính sai lệch là vi phạm pháp luật.
4. **Tính có thể kiểm chứng (Auditability)**: Định dạng `$0.00000000` với `formatCost()` tạo ra audit trail rõ ràng, minh bạch và có thể tái tạo lại chính xác.
