package com.opsmanager.organizations.domain.model;

import com.opsmanager.shared.domain.AggregateRoot;
import com.opsmanager.shared.domain.Uuids;
import com.opsmanager.shared.domain.validation.DocumentValidator;
import java.text.Normalizer;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/** Organização (tenant) do SaaS. O slug é único globalmente e imutável após a criação. */
public final class Organization extends AggregateRoot<UUID> {

    public static final int MAX_NAME_LENGTH = 120;
    public static final int MAX_SLUG_LENGTH = 140;
    public static final String DEFAULT_TIMEZONE = "America/Sao_Paulo";

    private final UUID id;
    private String name;
    private final String slug;
    private String document;
    private String timezone;
    private final OrganizationStatus status;
    private final Instant createdAt;
    private Instant updatedAt;

    private Organization(
            UUID id,
            String name,
            String slug,
            String document,
            String timezone,
            OrganizationStatus status,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = requireValidName(name);
        this.slug = requireValidSlug(slug);
        this.document = normalizeAndValidateDocument(document);
        this.timezone = requireValidTimezone(timezone);
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static Organization create(
            String name, String document, String timezone, String slug, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new Organization(
                Uuids.timeOrdered(),
                name,
                slug,
                document,
                timezone == null || timezone.isBlank() ? DEFAULT_TIMEZONE : timezone,
                OrganizationStatus.ACTIVE,
                now,
                now);
    }

    public static Organization reconstitute(
            UUID id,
            String name,
            String slug,
            String document,
            String timezone,
            OrganizationStatus status,
            Instant createdAt,
            Instant updatedAt) {
        return new Organization(id, name, slug, document, timezone, status, createdAt, updatedAt);
    }

    public void update(String newName, String newDocument, String newTimezone, Instant now) {
        this.name = requireValidName(newName);
        this.document = normalizeAndValidateDocument(newDocument);
        this.timezone = requireValidTimezone(newTimezone);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    /**
     * Gera um slug a partir do nome (minúsculas, sem acentos, separado por hífen) e garante
     * unicidade acrescentando sufixo numérico (-2, -3, ...) quando necessário.
     */
    public static String uniqueSlug(String name, Predicate<String> slugExists) {
        String base = slugify(name);
        String candidate = base;
        int suffix = 2;
        while (slugExists.test(candidate)) {
            String suffixText = "-" + suffix;
            int maxBaseLength = MAX_SLUG_LENGTH - suffixText.length();
            String truncated =
                    base.length() > maxBaseLength ? base.substring(0, maxBaseLength) : base;
            truncated = truncated.replaceAll("-+$", "");
            candidate = (truncated.isEmpty() ? "org" : truncated) + suffixText;
            suffix++;
        }
        return candidate;
    }

    public static String slugify(String name) {
        if (name == null) {
            return "org";
        }
        String normalized =
                Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug =
                normalized
                        .toLowerCase(Locale.ROOT)
                        .replaceAll("[^a-z0-9]+", "-")
                        .replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) {
            slug = "org";
        }
        return slug.length() > MAX_SLUG_LENGTH ? slug.substring(0, MAX_SLUG_LENGTH) : slug;
    }

    private static String requireValidName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Nome da organização é obrigatório.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Nome da organização deve ter no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private static String requireValidSlug(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Slug da organização é obrigatório.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_SLUG_LENGTH) {
            throw new IllegalArgumentException("Slug da organização é muito longo.");
        }
        return trimmed;
    }

    private static String normalizeAndValidateDocument(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!DocumentValidator.isValid(value)) {
            throw new IllegalArgumentException(
                    "Documento inválido (informe um CPF ou CNPJ válido).");
        }
        return DocumentValidator.normalize(value);
    }

    private static String requireValidTimezone(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Fuso horário é obrigatório.");
        }
        String trimmed = value.trim();
        try {
            ZoneId.of(trimmed);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Fuso horário inválido: " + trimmed + ".");
        }
        return trimmed;
    }

    @Override
    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String slug() {
        return slug;
    }

    public String document() {
        return document;
    }

    public String timezone() {
        return timezone;
    }

    public OrganizationStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
