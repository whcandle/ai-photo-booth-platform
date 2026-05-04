package com.mg.platform.common.enums;

public final class LegacyEnumMapper {
    private LegacyEnumMapper() {}

    public static <E extends Enum<E> & LegacyCodeEnum> E fromCode(Class<E> enumClass, String code) {
        if (code == null) {
            return null;
        }
        for (E value : enumClass.getEnumConstants()) {
            if (value.getCode().equalsIgnoreCase(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown code '" + code + "' for enum " + enumClass.getSimpleName());
    }

    public static <E extends Enum<E> & LegacyCodeEnum> E fromNameOrCode(Class<E> enumClass, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String candidate = raw.trim();
        for (E value : enumClass.getEnumConstants()) {
            if (value.getCode().equalsIgnoreCase(candidate) || value.name().equalsIgnoreCase(candidate)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown name/code '" + raw + "' for enum " + enumClass.getSimpleName());
    }

    public static <E extends Enum<E> & LegacyCodeEnum> String toCode(E value) {
        return value == null ? null : value.getCode();
    }
}

