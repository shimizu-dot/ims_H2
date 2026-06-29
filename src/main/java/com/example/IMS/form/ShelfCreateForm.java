package com.example.IMS.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ShelfCreateForm {
    @NotBlank(message = "棚名は必須です")
    @Size(min = 1, max = 1, message = "棚名は1文字で入力してください")
    @Pattern(regexp = "^[A-Za-z0-9ぁ-んァ-ヶ一-龠]$", message = "棚名は1文字で入力してください")
    private String shelfName;

    public String getShelfName() { return shelfName; }
    public void setShelfName(String shelfName) { this.shelfName = shelfName; }
}
