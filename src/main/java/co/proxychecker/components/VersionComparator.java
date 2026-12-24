package co.proxychecker.components;

/** Compares application versions independently of the release source. */
final class VersionComparator {

    private VersionComparator() {
    }

    /**
     * Compares two dotted version strings numerically, e.g. {@code 1.10 > 1.9} and {@code 2.0 > 1.10}.
     * A leading "v" is ignored and missing components count as zero.
     *
     * @return a negative number, zero, or a positive number as {@code a} is lower, equal or higher than {@code b}
     * @throws IllegalArgumentException if a version contains no numeric components
     */
    static int compare(String a, String b) {
        int[] left = parse(a);
        int[] right = parse(b);
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            int l = i < left.length ? left[i] : 0;
            int r = i < right.length ? right[i] : 0;
            if (l != r) {
                return Integer.compare(l, r);
            }
        }
        return 0;
    }

    private static int[] parse(String version) {
        String v = version.trim();
        if (v.startsWith("v") || v.startsWith("V")) {
            v = v.substring(1);
        }
        String[] parts = v.split("\\.");
        int[] numbers = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String digits = parts[i].replaceAll("^(\\d+).*$", "$1");
            if (digits.isEmpty() || !digits.chars().allMatch(Character::isDigit)) {
                throw new IllegalArgumentException("Not a version: " + version);
            }
            numbers[i] = Integer.parseInt(digits);
        }
        return numbers;
    }
}
