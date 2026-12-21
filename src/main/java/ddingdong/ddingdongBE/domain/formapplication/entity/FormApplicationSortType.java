package ddingdong.ddingdongBE.domain.formapplication.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;

@RequiredArgsConstructor
@Getter
public enum FormApplicationSortType {
    SUBMITTED("지원 순서", Sort.by("id")),
    NAME("이름 가나다순", Sort.by("name", "id"));

    private final String description;
    private final Sort sort;
}
