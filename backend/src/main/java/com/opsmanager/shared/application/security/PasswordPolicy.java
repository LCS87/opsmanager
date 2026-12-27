package com.opsmanager.shared.application.security;

import com.opsmanager.shared.application.exception.BusinessRuleException;

/**
 * Política de senha forte (docs/05, seção 2): 10 a 128 caracteres, com maiúscula, minúscula, número
 * e caractere especial.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;
    public static final String MESSAGE =
            "A senha deve ter entre 10 e 128 caracteres, com letra maiúscula, letra minúscula,"
                    + " número e caractere especial.";

    private PasswordPolicy() {}

    public static boolean isValid(String password) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            return false;
        }
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isUpperCase(c)) {
                upper = true;
            } else if (Character.isLowerCase(c)) {
                lower = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            } else if (!Character.isWhitespace(c)) {
                special = true;
            }
        }
        return upper && lower && digit && special;
    }

    public static void validate(String password) {
        if (!isValid(password)) {
            throw new BusinessRuleException(MESSAGE);
        }
    }
}
