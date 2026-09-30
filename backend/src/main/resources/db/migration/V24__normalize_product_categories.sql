-- Preserve existing category IDs so Product references remain valid while
-- aligning names and adding the missing categories from the public taxonomy.
UPDATE categories SET name = '렌즈/아이케어' WHERE id = 5 AND parent_id IS NULL;
UPDATE categories SET name = '프래그런스' WHERE id = 6 AND parent_id IS NULL;
UPDATE categories SET name = '크림/로션' WHERE parent_id = 1 AND name = '크림';
UPDATE categories SET name = '아이 메이크업' WHERE parent_id = 2 AND name = '아이';
UPDATE categories SET name = '립 메이크업' WHERE parent_id = 2 AND name = '틴트';
UPDATE categories SET name = '립밤/립케어' WHERE parent_id = 2 AND name = '립밤';

INSERT INTO categories (parent_id, name, display_order)
SELECT NULL, '클렌징', 2
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE parent_id IS NULL AND name = '클렌징');

UPDATE categories SET display_order = display_order + 1
WHERE parent_id IS NULL AND name IN ('색조', '바디', '헤어', '렌즈/아이케어', '프래그런스', '기타');

INSERT INTO categories (parent_id, name, display_order)
SELECT id, '마스크팩', 8 FROM categories WHERE parent_id IS NULL AND name = '기초'
AND NOT EXISTS (SELECT 1 FROM categories c2 WHERE c2.parent_id = categories.id AND c2.name = '마스크팩');
INSERT INTO categories (parent_id, name, display_order)
SELECT id, '하이라이터', 8 FROM categories WHERE parent_id IS NULL AND name = '색조'
AND NOT EXISTS (SELECT 1 FROM categories c2 WHERE c2.parent_id = categories.id AND c2.name = '하이라이터');
INSERT INTO categories (parent_id, name, display_order)
SELECT id, '바디워시', 2 FROM categories WHERE parent_id IS NULL AND name = '바디'
AND NOT EXISTS (SELECT 1 FROM categories c2 WHERE c2.parent_id = categories.id AND c2.name = '바디워시');

INSERT INTO categories (parent_id, name, display_order)
SELECT id, child.name, child.display_order
FROM categories parent
JOIN (SELECT '클렌징폼' name, 1 display_order UNION ALL SELECT '클렌징오일', 2 UNION ALL
      SELECT '클렌징밤', 3 UNION ALL SELECT '클렌징워터', 4 UNION ALL
      SELECT '클렌징티슈', 5 UNION ALL SELECT '립앤아이리무버', 6) child
WHERE parent.parent_id IS NULL AND parent.name = '클렌징'
AND NOT EXISTS (SELECT 1 FROM categories c2 WHERE c2.parent_id = parent.id AND c2.name = child.name);

-- Existing 기타 data is retained but hidden from new selections.
UPDATE categories SET active = FALSE WHERE name = '기타';
