package com.example.IMS.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UserForm {

    @NotBlank(message = "ログインIDは必須です")
    @Size(max = 50, message = "ログインIDは50文字以内で入力してください")
    private String userCode;

    @NotBlank(message = "権限は必須です")
    @Pattern(regexp = "ADMIN|USER", message = "権限はADMINまたはUSERを指定してください")
    private String role;

    @Size(max = 255, message = "パスワードは255文字以内で入力してください")
    private String password;

    public String getUserCode() {
        return userCode;
    }

    public void setUserCode(String userCode) {
        this.userCode = userCode;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
