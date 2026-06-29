package com.example.IMS.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class SupplierForm {

    @NotBlank(message = "企業名は必須です")
    @Size(max = 50, message = "企業名は50文字以内で入力してください")
    private String name;

    @Size(max = 255, message = "説明は255文字以内で入力してください")
    private String description;

    @Size(max = 255, message = "住所は255文字以内で入力してください")
    private String address;

    @NotBlank(message = "電話は必須です")
    @Size(max = 30, message = "電話番号は30文字以内で入力してください")
    private String phone;

    @Email(message = "メールアドレスの形式が不正です")
    @Size(max = 255, message = "メールアドレスは255文字以内で入力してください")
    private String email;

    @Size(max = 50, message = "担当者名は50文字以内で入力してください")
    private String contactPerson;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
}
