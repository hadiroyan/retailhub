package org.hadiroyan.retailhub.utils;

import java.text.Normalizer;
import java.text.Normalizer.Form;

import org.hadiroyan.retailhub.repository.StoreRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class SlugUtil {

    @Inject
    StoreRepository storeRepository;

    public static String toSlug(String input) {
        if (input == null || input.isBlank())
            return "";

        String normalized = Normalizer.normalize(input, Form.NFD);
        String slug = normalized
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "") // remove accents
                .toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "") // keep alphanumeric, space, dash
                .trim()
                .replaceAll("\\s+", "-") // spaces → dash
                .replaceAll("-{2,}", "-") // collapse multiple dashes
                .replaceAll("^-|-$", "");
        if (slug.isEmpty())
            return "untitled"; // the name has no latin letter or digit
        // The column holds 255 characters: leave room for a "-2" suffix
        return slug.length() > 240 ? slug.substring(0, 240) : slug;
    }

    // Generate unique slug, append suffix number when slug is already use
    public String generateUniqueSlug(String name) {
        String baseSlug = toSlug(name);
        String candidate = baseSlug;
        int counter = 2;

        while (storeRepository.existsBySlug(candidate)) {
            candidate = baseSlug + "-" + counter++;
        }
        return candidate;
    }
}
