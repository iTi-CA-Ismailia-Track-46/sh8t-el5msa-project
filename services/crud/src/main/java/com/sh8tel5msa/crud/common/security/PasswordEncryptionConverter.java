package com.sh8tel5msa.crud.common.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Value;

@Converter
public class PasswordEncryptionConverter
    implements AttributeConverter<String, String>
{

    @Value("${encryption.key}")
    private String encryptionKey;

    @Override
    public String convertToDatabaseColumn(String plaintext) {
        // AES encrypt → base64
        try {
            return AesUtils.encrypt(plaintext, encryptionKey);
        } catch (Exception e) {
            throw new RuntimeException("Failed to encrypt password", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String encrypted) {
        // base64 → AES decrypt
        try {
            return AesUtils.decrypt(encrypted, encryptionKey);
        } catch (Exception e) {
            throw new RuntimeException("Failed to decrypt password", e);
        }
    }
}
