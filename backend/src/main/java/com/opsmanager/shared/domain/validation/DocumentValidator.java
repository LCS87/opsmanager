package com.opsmanager.shared.domain.validation;

/** Validação de CPF (11 dígitos) e CNPJ (14 dígitos) pelos dígitos verificadores. */
public final class DocumentValidator {

    private static final int[] CNPJ_WEIGHTS_1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] CNPJ_WEIGHTS_2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private DocumentValidator() {}

    /** Remove caracteres não numéricos; retorna {@code null} para entrada nula ou sem dígitos. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    public static boolean isValid(String raw) {
        String digits = normalize(raw);
        if (digits == null) {
            return false;
        }
        return switch (digits.length()) {
            case 11 -> isValidCpf(digits);
            case 14 -> isValidCnpj(digits);
            default -> false;
        };
    }

    private static boolean isValidCpf(String digits) {
        if (allSame(digits)) {
            return false;
        }
        int sum1 = 0;
        for (int i = 0; i < 9; i++) {
            sum1 += (digits.charAt(i) - '0') * (10 - i);
        }
        int dv1 = checkDigit(sum1);
        if (digits.charAt(9) - '0' != dv1) {
            return false;
        }
        int sum2 = 0;
        for (int i = 0; i < 9; i++) {
            sum2 += (digits.charAt(i) - '0') * (11 - i);
        }
        sum2 += dv1 * 2;
        return digits.charAt(10) - '0' == checkDigit(sum2);
    }

    private static boolean isValidCnpj(String digits) {
        if (allSame(digits)) {
            return false;
        }
        int dv1 = weightedCheckDigit(digits, CNPJ_WEIGHTS_1);
        if (digits.charAt(12) - '0' != dv1) {
            return false;
        }
        // Os 13 pesos do segundo dígito incidem sobre os 12 dígitos-base + o primeiro DV.
        int dv2 = weightedCheckDigit(digits, CNPJ_WEIGHTS_2);
        return digits.charAt(13) - '0' == dv2;
    }

    private static int weightedCheckDigit(String digits, int[] weights) {
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += (digits.charAt(i) - '0') * weights[i];
        }
        return checkDigit(sum);
    }

    private static int checkDigit(int sum) {
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static boolean allSame(String digits) {
        char first = digits.charAt(0);
        for (int i = 1; i < digits.length(); i++) {
            if (digits.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }
}
