package com.opsmanager.shared.application.web;

/** Extrai o IP do cliente a partir do header X-Forwarded-For (primeiro valor) ou remoteAddr. */
public final class ClientIpResolver {

    public static final String FORWARDED_FOR_HEADER = "X-Forwarded-For";
    public static final String UNKNOWN = "unknown";
    private static final int MAX_LENGTH = 45;

    private ClientIpResolver() {}

    public static String resolve(String forwardedFor, String remoteAddress) {
        String ip = null;
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            // Limite 2 garante que uma lista vazia (ex.: header ",") não gere array vazio.
            String first = forwardedFor.split(",", 2)[0].trim();
            if (!first.isEmpty()) {
                ip = first;
            }
        }
        if (ip == null) {
            ip = remoteAddress == null || remoteAddress.isBlank() ? UNKNOWN : remoteAddress;
        }
        return ip.length() > MAX_LENGTH ? ip.substring(0, MAX_LENGTH) : ip;
    }
}
