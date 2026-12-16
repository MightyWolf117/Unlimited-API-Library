package com.unlimited.api.entity;

/**
 * Contract for specifications, profiles, or rules that can validate and normalize
 * themselves into a vanilla-safe state before being applied to Minecraft entities.
 *
 * @param <T> concrete sanitized type
 */
@FunctionalInterface
public interface ISanitizable<T> {

    /**
     * Returns a validated, sanitized representation safe for vanilla engine translation.
     *
     * @return sanitized instance
     */
    T sanitize();
}
