CREATE TABLE categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    parent_id BIGINT NULL,
    name VARCHAR(100) NOT NULL,
    display_order INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_categories_parent
        FOREIGN KEY (parent_id) REFERENCES categories (id),
    CONSTRAINT uk_categories_parent_name
        UNIQUE (parent_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO categories (id, parent_id, name, display_order) VALUES
(1, NULL, '기초', 1),
(2, NULL, '색조', 2),
(3, NULL, '바디', 3),
(4, NULL, '헤어', 4),
(5, NULL, '아이제품', 5),
(6, NULL, '향수', 6),
(7, NULL, '기타', 7);

INSERT INTO categories (parent_id, name, display_order) VALUES
(1, '토너', 1),
(1, '토너패드', 2),
(1, '세럼', 3),
(1, '앰플', 4),
(1, '크림', 5),
(1, '미스트', 6),
(1, '선크림', 7),
(2, '쿠션', 1),
(2, '파운데이션', 2),
(2, '아이', 3),
(2, '틴트', 4),
(2, '립밤', 5),
(2, '컨실러', 6),
(2, '블러셔', 7),
(2, '쉐딩', 8),
(2, '파우더', 9),
(2, '픽서', 10),
(3, '바디로션', 1),
(3, '바디크림', 2),
(3, '바디스크럽', 3),
(4, '샴푸', 1),
(4, '트리트먼트', 2),
(4, '헤어오일', 3),
(4, '헤어팩', 4),
(5, '렌즈', 1),
(5, '렌즈세척액', 2),
(5, '안약', 3),
(5, '인공눈물', 4),
(6, '향수', 1),
(6, '바디미스트', 2),
(7, '기타', 1);
