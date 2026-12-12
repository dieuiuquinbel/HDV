-- ===================================================================
-- Migration: V6__cleanup_legacy_courts_and_sports.sql
-- Muc dich: Don sach du lieu rac/cu con ton dong trong court_db:
--           - Xoa cac san cu (Pickleball, Bong Chuyen, A3/A4, Futsal, san trung ma BD-CS3-02)
--             khong thuoc 30 san vat ly thuc te cua 3 co so Ha Noi.
--           - Xoa operating_hours va price_rules mo coi theo san da xoa.
--           - Xoa cac loai hinh san catalog khong su dung (giu dung 10 loai cua 30 san).
--           - Xoa 2 mon the thao thua PICKLEBALL va VOLLEYBALL khoi sport_types
--             (giu dung 4 bo mon thuc te: FOOTBALL, BADMINTON, BASKETBALL, TENNIS).
-- ===================================================================

-- 1. Xoa cac san cu khong thuoc danh muc 30 san chuan hoa
DELETE FROM courts
WHERE court_code IS NULL
   OR court_code NOT IN (
       'BD-CS1-01', 'BD-CS1-02', 'BD-CS1-03', 'CL-CS1-01', 'CL-CS1-02',
       'BR-CS1-01', 'BR-CS1-02', 'TN-CS1-01', 'TN-CS1-02', 'TN-CS1-03',
       'BD-CS2-01', 'BD-CS2-02', 'BD-CS2-03', 'CL-CS2-01', 'CL-CS2-02',
       'BR-CS2-01', 'BR-CS2-02', 'TN-CS2-01', 'TN-CS2-02', 'TN-CS2-03',
       'BD-CS3-01', 'BD-CS3-02', 'BD-CS3-03', 'CL-CS3-01', 'CL-CS3-02',
       'BR-CS3-01', 'BR-CS3-02', 'TN-CS3-01', 'TN-CS3-02', 'TN-CS3-03'
   );

-- 2. Xoa ban ghi san trung court_code (vi du BD-CS3-02 ban cu id lon hon)
DELETE c1 FROM courts c1
INNER JOIN courts c2
  ON c1.court_code = c2.court_code
 AND c1.id > c2.id;

-- 3. Xoa khung gio hoat dong va quy tac gia mo coi cua cac san da xoa
DELETE FROM operating_hours
WHERE court_id NOT IN (SELECT id FROM courts);

DELETE FROM price_rules
WHERE court_id NOT IN (SELECT id FROM courts);

-- 4. Xoa cac loai hinh san catalog du thua khong duoc 30 san su dung
DELETE FROM court_type_catalog
WHERE code NOT IN (
    'FOOTBALL_5_TURF', 'FOOTBALL_7_TURF', 'FOOTBALL_11_GRASS',
    'BADMINTON_PVC', 'BADMINTON_PRO',
    'BASKETBALL_5X5_WOOD', 'BASKETBALL_3X3',
    'TENNIS_HARD_COURT', 'TENNIS_CLAY', 'TENNIS_GRASS'
)
  AND id NOT IN (SELECT DISTINCT court_type_id FROM courts);

-- 5. Xoa cac bo mon khong co san thuc te (PICKLEBALL, VOLLEYBALL) khoi sport_types
DELETE FROM sport_types
WHERE code NOT IN ('FOOTBALL', 'BADMINTON', 'BASKETBALL', 'TENNIS')
  AND id NOT IN (SELECT DISTINCT sport_type_id FROM court_type_catalog)
  AND id NOT IN (SELECT DISTINCT sport_type_id FROM courts);
