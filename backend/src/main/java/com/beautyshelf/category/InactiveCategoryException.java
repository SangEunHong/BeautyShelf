package com.beautyshelf.category;

public class InactiveCategoryException extends RuntimeException {

    public InactiveCategoryException() {
        super("비활성화된 카테고리는 선택할 수 없습니다.");
    }
}
