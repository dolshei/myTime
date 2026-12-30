package com.mytime.member;

import com.mytime.auth.CurrentMember;
import com.mytime.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@Transactional
class CategoryController {

    private static final int MAX_CATEGORIES = 10;

    record CategoryRequest(
            @NotBlank(message = "영역 이름을 입력해 주세요.") @Size(max = 20, message = "영역 이름은 20자까지 쓸 수 있어요.") String name,
            @NotNull(message = "색을 골라 주세요.") @Pattern(regexp = "#[0-9A-F]{6}", message = "색을 골라 주세요.") String color) {
    }

    record CategoryView(Long id, String name, String color) {
        static CategoryView of(Category category) {
            return new CategoryView(category.getId(), category.getName(), category.getColor());
        }
    }

    private final CategoryRepository categories;

    CategoryController(CategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping
    List<CategoryView> list(@CurrentMember Long memberId) {
        return categories.findByMemberIdOrderBySortOrderAscIdAsc(memberId).stream().map(CategoryView::of).toList();
    }

    @PostMapping
    CategoryView add(@CurrentMember Long memberId, @Valid @RequestBody CategoryRequest request) {
        List<Category> existing = categories.findByMemberIdOrderBySortOrderAscIdAsc(memberId);
        if (existing.size() >= MAX_CATEGORIES) {
            throw new ApiException(HttpStatus.CONFLICT, "TOO_MANY_CATEGORIES", "영역은 10개까지 만들 수 있어요.");
        }
        String name = request.name().strip();
        checkName(existing, null, name);
        int order = existing.isEmpty() ? 0 : existing.getLast().getSortOrder() + 1;
        return CategoryView.of(categories.save(new Category(memberId, name, request.color(), order)));
    }

    @PutMapping("/{id}")
    CategoryView change(@CurrentMember Long memberId, @PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        Category category = find(memberId, id);
        String name = request.name().strip();
        checkName(categories.findByMemberIdOrderBySortOrderAscIdAsc(memberId), id, name);
        category.change(name, request.color());
        return CategoryView.of(category);
    }

    /** 이 영역의 할 일은 지우지 않고 영역 없음으로 남긴다. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@CurrentMember Long memberId, @PathVariable Long id) {
        categories.delete(find(memberId, id));
    }

    private Category find(Long memberId, Long id) {
        return categories.findByIdAndMemberId(id, memberId).orElseThrow(ApiException::notFound);
    }

    private static void checkName(List<Category> existing, Long id, String name) {
        if (existing.stream().anyMatch(other -> !Objects.equals(other.getId(), id) && other.getName().equalsIgnoreCase(name))) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_CATEGORY", "같은 이름의 영역이 이미 있어요.");
        }
    }
}
