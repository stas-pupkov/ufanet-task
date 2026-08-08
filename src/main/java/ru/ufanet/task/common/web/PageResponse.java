package ru.ufanet.task.common.web;

import java.util.List;

/**
 * Постраничный ответ API.
 *
 * @param content       содержимое текущей страницы
 * @param page          номер страницы, начиная с 0
 * @param size          размер страницы
 * @param totalElements общее количество элементов
 * @param totalPages    общее количество страниц
 * @param <T>           тип элемента страницы
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = size == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PageResponse<>(content, page, size, totalElements, totalPages);
    }
}
