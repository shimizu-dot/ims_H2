package com.example.IMS.form;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ShelfSettingForm {
    @NotBlank(message = "棚名は必須です")
    @Size(min = 1, max = 1, message = "棚名は1文字で入力してください")
    @Pattern(regexp = "^[A-Za-z0-9ぁ-んァ-ヶ一-龠]$", message = "棚名は1文字で入力してください")
    private String shelfName;

    @NotNull(message = "番号は必須です")
    @Min(value = 1, message = "番号は1〜99で入力してください")
    @Max(value = 99, message = "番号は1〜99で入力してください")
    private Integer shelfNumber;

    public String getShelfName() { return shelfName; }
    public void setShelfName(String shelfName) { this.shelfName = shelfName; }

    public Integer getShelfNumber() { return shelfNumber; }
    public void setShelfNumber(Integer shelfNumber) { this.shelfNumber = shelfNumber; }
}
