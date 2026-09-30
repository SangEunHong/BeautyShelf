-- Preserve the existing fallback category IDs and Product foreign keys while
-- making the category explicitly internal-only.
UPDATE categories
SET name = '미분류'
WHERE name = '기타';
