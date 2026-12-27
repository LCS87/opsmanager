package com.opsmanager.audit.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Sanitização defensiva dos estados before/after da auditoria: remove qualquer chave que possa
 * carregar segredos (senhas, tokens, hashes, segredos, credenciais), recursivamente em mapas e
 * listas. A allowlist por entidade é responsabilidade de quem publica o evento.
 */
public final class AuditSanitizer {

    private static final List<String> BLOCKED_FRAGMENTS =
            List.of(
                    "password",
                    "senha",
                    "token",
                    "hash",
                    "secret",
                    "segredo",
                    "authorization",
                    "credential");

    private AuditSanitizer() {}

    public static Map<String, Object> sanitize(Map<String, Object> state) {
        if (state == null) {
            return null;
        }
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : state.entrySet()) {
            if (isBlocked(entry.getKey())) {
                continue;
            }
            sanitized.put(entry.getKey(), sanitizeValue(entry.getValue()));
        }
        return sanitized;
    }

    private static boolean isBlocked(String key) {
        if (key == null) {
            return false;
        }
        String normalized = key.toLowerCase(Locale.ROOT);
        for (String fragment : BLOCKED_FRAGMENTS) {
            if (normalized.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static Object sanitizeValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> nested = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                if (!isBlocked(key)) {
                    nested.put(key, sanitizeValue(entry.getValue()));
                }
            }
            return nested;
        }
        if (value instanceof List<?> list) {
            List<Object> sanitizedList = new ArrayList<>(list.size());
            for (Object item : list) {
                sanitizedList.add(sanitizeValue(item));
            }
            return sanitizedList;
        }
        return value;
    }
}
