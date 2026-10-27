package dev.importflow.shared;
import java.util.List;
public record Page<T>(List<T> items, int page, int size, long totalElements) {
    public long getTotalPages() { return (totalElements + size - 1) / size; }
    public boolean isHasNext() { return (long) (page + 1) * size < totalElements; }
    public static long offset(int page, int size) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100) {
            throw ApiException.badRequest("page must be 0–1000000 and size must be 1–100");
        }
        return (long) page * size;
    }
}
