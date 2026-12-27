package com.ishaan.schemasentinel;

public record PgVersion(int major, int minor, String raw) {

    public static PgVersion ofMajor(int major) {
        return new PgVersion(major, 0, "PostgreSQL " + major + ".0");
    }

    public static PgVersion parse(String versionString) {
        if (versionString == null || versionString.isBlank()) {
            return ofMajor(16);
        }
        String[] parts = versionString.trim().split("\\s+");
        for (int i = 0; i < parts.length; i++) {
            if ("PostgreSQL".equalsIgnoreCase(parts[i]) && i + 1 < parts.length) {
                String[] nums = parts[i + 1].split("\\.");
                try {
                    int major = Integer.parseInt(nums[0]);
                    int minor = nums.length > 1 ? Integer.parseInt(nums[1].replaceAll("\\D.*", "")) : 0;
                    return new PgVersion(major, minor, versionString);
                } catch (NumberFormatException ignored) {
                    break;
                }
            }
        }
        return ofMajor(16);
    }

    public boolean atLeast(int targetMajor) {
        return this.major >= targetMajor;
    }
}