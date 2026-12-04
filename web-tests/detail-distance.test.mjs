// Màn Chi tiết (bản web): khoảng cách lấy theo đường bộ OSRM như bản Android (chạy: node --test web-tests/).
// Lỗi cũ: Bảo tàng Mỹ thuật TP.HCM hiện 15,7 km (đường chim bay) trong khi Google Maps chỉ đường 20 km.
import { test } from "node:test";
import assert from "node:assert/strict";
import { makeTable, START, estimateTable, roadKmTo } from "../docs/app/js/route.js";

const museum = { id: "museum", name: "Bảo tàng Mỹ thuật", lat: 10.769646, lng: 106.699247 };
const me = { lat: 10.8932, lng: 106.6365 };

test("có bảng OSRM thì lấy quãng đường bộ từ vị trí người dùng tới điểm", () => {
  const road = makeTable([START, "museum"], [[0, 20.1], [20.1, 0]], [[0, 45], [45, 0]], true);
  assert.equal(roadKmTo(road, "museum"), 20.1);
});

test("mất mạng (bảng ước lượng) hoặc thiếu điểm thì không có số đường bộ, giữ số chim bay", () => {
  assert.equal(roadKmTo(estimateTable(me, [museum]), "museum"), null);
  const road = makeTable([START, "museum"], [[0, 20.1], [20.1, 0]], [[0, 45], [45, 0]], true);
  assert.equal(roadKmTo(road, "khong-co"), null);
  assert.equal(roadKmTo(null, "museum"), null);
});

test("địa chỉ quán bỏ ngoặc kép và dấu phẩy thừa do công cụ xuất file", async () => {
  const { cleanAddress } = await import("../docs/app/js/data.js");
  assert.equal(cleanAddress('"44, 1st floor" Lý Tự Trọng'), "44, 1st floor Lý Tự Trọng");
  assert.equal(cleanAddress('"Hẻm 635 đường 30/4,, ,", Q. Ninh Kiều'), "Hẻm 635 đường 30/4, Q. Ninh Kiều");
  assert.equal(cleanAddress("12 Lê Lợi, Quận 1"), "12 Lê Lợi, Quận 1");
  assert.equal(cleanAddress(""), "");
});
