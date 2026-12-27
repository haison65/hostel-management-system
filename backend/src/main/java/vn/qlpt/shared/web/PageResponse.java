package vn.qlpt.shared.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** The answer of every list (SRS 7.1). */
public record PageResponse<T>(List<T> items, int page, int size, long total) {

  public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> toItem) {
    return new PageResponse<>(
        page.getContent().stream().map(toItem).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements());
  }
}
