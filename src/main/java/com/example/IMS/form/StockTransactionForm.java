package com.example.IMS.form;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class StockTransactionForm {

    @NotBlank(message = "JANコードは必須です")
    @Pattern(regexp = "^[0-9]{8,14}$", message = "JANコードは8〜14桁の数字で入力してください")
    private String janCode;

    @NotBlank(message = "区分は必須です")
    @Pattern(regexp = "INBOUND|OUTBOUND|ADJUST", message = "入庫・出庫・調整を選択してください")
    private String movementType;

    @NotNull(message = "数量は必須です")
    private Integer quantity;

    @NotNull(message = "日付は必須です")
    private LocalDate occurredAt;

    @NotBlank(message = "理由は必須です")
    private String reason;

    @NotNull(message = "金額は必須です")
    @Min(value = 0, message = "金額は0以上で入力してください")
    private Integer amount;

    private LocalDate expiryDate;

    @Size(max = 255, message = "備考は255文字以内で入力してください")
    private String note;

    public String getJanCode() { return janCode; }
    public void setJanCode(String janCode) { this.janCode = janCode; }
    public String getMovementType() { return movementType; }
    public void setMovementType(String movementType) { this.movementType = movementType; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public LocalDate getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDate occurredAt) { this.occurredAt = occurredAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Integer getAmount() { return amount; }
    public void setAmount(Integer amount) { this.amount = amount; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
