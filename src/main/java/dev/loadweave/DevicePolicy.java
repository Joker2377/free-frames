package dev.loadweave;

public final class DevicePolicy {
    static final int PACING_PROCESSORS = 6;
    static final int REPORT_PROCESSORS = 3;
    private static final int BYTES_PER_PIXEL = 4;
    private static final int MAX_SURFACE_IMAGES = 6;
    private static final int SURFACE_MEMORY_SHARE = 64;

    private DevicePolicy() {}

    public static boolean pacing(String os, String vendor, boolean discrete, int processors) {
        return os.startsWith("Windows") && "NVIDIA".equalsIgnoreCase(vendor) && discrete && processors >= PACING_PROCESSORS;
    }

    public static int imageCount(int requested, int maximum, int width, int height, long videoMemory) {
        int limit = maximum == 0 ? MAX_SURFACE_IMAGES : Math.min(maximum, MAX_SURFACE_IMAGES);
        if (width <= 0 || height <= 0 || requested >= limit) return requested;
        long imageBytes = (long) width * height * BYTES_PER_PIXEL;
        long spare = videoMemory / SURFACE_MEMORY_SHARE / imageBytes;
        return (int) Math.min(limit, requested + spare);
    }
}
