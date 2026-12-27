package vn.qlpt.shared.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** The part of a list that the caller wants (SRS 7.1). The queries decide the order. */
@ParameterObject
public record PageQuery(@Min(0) Integer page, @Min(1) @Max(100) Integer size) {

  public PageQuery {
    page = page == null ? 0 : page;
    size = size == null ? 20 : size;
  }

  public Pageable pageable() {
    return PageRequest.of(page, size);
  }
}
