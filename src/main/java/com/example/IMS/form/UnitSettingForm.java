package com.example.IMS.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UnitSettingForm {
    @NotBlank(message = "単位名は必須です")
    @Size(max = 100, message = "単位名は100文字以内で入力してください")
    private String unitName;

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
}
