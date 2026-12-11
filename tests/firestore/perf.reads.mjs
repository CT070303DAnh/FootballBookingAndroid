// Đo số lượt đọc Firestore (đơn vị tính phí) của luồng khám phá sân:
// truy vấn TRƯỚC tối ưu (commit 4e611ce) so với SAU tối ưu, trên cùng dữ liệu.
//
// Chạy: npm run perf:reads   (cần Java cho Firestore emulator)
//
// Cách tính theo bảng giá Firestore: mỗi document trả về = 1 lượt đọc; truy vấn
// không trả document nào vẫn tính 1 lượt; get() một document (kể cả không tồn
// tại) = 1 lượt. Snapshot listener tính như một truy vấn ở lần tải đầu.
import { writeFileSync, mkdirSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, doc, getDoc, getDocs, limit, query, startAfter, where, writeBatch } from 'firebase/firestore';

if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error('Use npm run perf:reads; emulator required.');

const DATE = '2099-01-01';
const SLOT = { slotId: 'slot_7', startTime: '18:30', endTime: '20:00' };

// Phân bố dữ liệu giả lập (tất định).
function makePitches(total) {
  const pitches = [];
  for (let i = 0; i < total; i++) {
    const r = i % 20;
    const p = { pitchId: `p${i}`, ownerId: `owner${i % 7}`, name: `Sân ${i}`, type: ['5', '7', '11'][i % 3],
      basePrice: 200000, rating: (i * 37 % 50) / 10, bookingPolicyVersion: 2, useDefaultSlots: true,
      status: 'available', moderationStatus: 'approved' };
    if (r === 0) p.status = 'closed';                    // 5%  đóng
    else if (r === 1) p.status = 'maintenance';          // 5%  bảo trì
    else if (r === 2 || r === 3) p.moderationStatus = 'pending'; // 10% chờ duyệt
    else if (r === 4) p.moderationStatus = 'rejected';   // 5%  bị từ chối
    else if (r === 5 || r === 6) p.useDefaultSlots = false; // 10% lịch riêng
    else if (r === 7) p.bookingPolicyVersion = 0;        // 5%  chưa chuẩn bị lịch
    pitches.push(p);
  }
  return pitches;
}

const DEFAULT_SLOTS = [['slot_1','06:00','07:30'],['slot_2','07:30','09:00'],['slot_3','09:00','10:30'],
  ['slot_4','14:00','15:30'],['slot_5','15:30','17:00'],['slot_6','17:00','18:30'],['slot_7','18:30','20:00'],
  ['slot_8','20:00','21:30'],['slot_9','21:30','23:00']];

async function seed(env, pitches) {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    let batch = writeBatch(db); let ops = 0;
    const put = async (path, data) => {
      batch.set(doc(db, path), data);
      if (++ops === 450) { await batch.commit(); batch = writeBatch(db); ops = 0; }
    };
    for (const p of pitches) {
      await put(`pitches/${p.pitchId}`, p);
      if (!p.useDefaultSlots) {
        for (const [id, s, e] of DEFAULT_SLOTS) {
          await put(`pitches/${p.pitchId}/timeSlots/${id}`, { startTime: s, endTime: e, isActive: true, isPeakHour: false, surcharge: 0 });
        }
      }
      // 1/3 sân có document lịch cho ngày đó (một số slot đã có người đặt)
      if (Number(p.pitchId.slice(1)) % 3 === 0) {
        await put(`pitches/${p.pitchId}/availability/${DATE}`, { date: DATE, lastSlotId: 'slot_7',
          slots: { slot_7: { status: Number(p.pitchId.slice(1)) % 2 ? 'booked' : 'available', bookingId: 'b' } } });
      }
    }
    if (ops) await batch.commit();
  });
}

const reads = snap => Math.max(1, snap.size);

// ---------- TRƯỚC: commit 4e611ce ----------
async function homeBefore(db) {
  const snap = await getDocs(collection(db, 'pitches')); // listener không lọc
  return { reads: reads(snap), docs: snap.size };
}
async function availabilityBefore(db) {
  const snap = await getDocs(query(collection(db, 'pitches'), where('status', '==', 'available')));
  let total = reads(snap); const found = [];
  await Promise.all(snap.docs.map(async d => {
    const p = d.data();
    if (p.bookingPolicyVersion !== 2) return;
    const [slots, day] = await Promise.all([
      getDocs(collection(db, `pitches/${d.id}/timeSlots`)),
      getDoc(doc(db, `pitches/${d.id}/availability/${DATE}`))]);
    total += reads(slots) + 1;
    const hasSlot = slots.empty ? p.useDefaultSlots
      : slots.docs.some(s => s.id === SLOT.slotId && s.data().isActive);
    const state = day.exists() ? (day.data().slots?.[SLOT.slotId]?.status ?? 'available') : 'available';
    if (hasSlot && state === 'available') found.push(d.id);
  }));
  return { reads: total, docs: snap.size, found: found.length, foundIds: found };
}

// ---------- SAU: bản hiện tại ----------
const MAX = 200;
async function homeAfter(db) {
  const snap = await getDocs(query(collection(db, 'pitches'), where('status', '==', 'available'),
    where('moderationStatus', '==', 'approved'), limit(MAX)));
  return { reads: reads(snap), docs: snap.size };
}
async function availabilityAfter(db) {
  // Phân trang startAfter như AvailabilityRepository.loadDiscoverablePitches
  let total = 0; const docs = []; let last = null;
  for (let page = 0; page < 10; page++) {
    const base = [collection(db, 'pitches'), where('status', '==', 'available'),
      where('moderationStatus', '==', 'approved'), limit(MAX)];
    const snap = await getDocs(last ? query(...base, startAfter(last)) : query(...base));
    total += reads(snap); docs.push(...snap.docs);
    if (snap.size < MAX) break;
    last = snap.docs[snap.docs.length - 1];
  }
  const snap = { docs, size: docs.length };
  const found = [];
  await Promise.all(snap.docs.map(async d => {
    const p = d.data();
    if (p.bookingPolicyVersion !== 2) return;
    const day = await getDoc(doc(db, `pitches/${d.id}/availability/${DATE}`));
    total += 1;
    let hasSlot = true;
    if (!p.useDefaultSlots) {
      const slots = await getDocs(query(collection(db, `pitches/${d.id}/timeSlots`), limit(20)));
      total += reads(slots);
      hasSlot = slots.docs.some(s => s.id === SLOT.slotId && s.data().isActive);
    }
    const state = day.exists() ? (day.data().slots?.[SLOT.slotId]?.status ?? 'available') : 'available';
    if (hasSlot && state === 'available') found.push(d.id);
  }));
  return { reads: total, docs: snap.size, found: found.length, foundIds: found };
}

async function timed(fn) {
  const started = performance.now();
  const result = await fn();
  return { ...result, ms: Math.round(performance.now() - started) };
}

const env = await initializeTestEnvironment({ projectId: 'demo-football-booking' });
const rows = [];
for (const total of [50, 150, 300]) {
  const pitches = makePitches(total);
  await seed(env, pitches);
  await env.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    // Chạy mỗi luồng một lần để làm nóng emulator, rồi đo lần thứ hai.
    for (const fn of [homeBefore, homeAfter, availabilityBefore, availabilityAfter]) await fn(db);
    const hb = await timed(() => homeBefore(db)), ha = await timed(() => homeAfter(db));
    const ab = await timed(() => availabilityBefore(db)), aa = await timed(() => availabilityAfter(db));
    // Kết quả mới phải là tập con hợp lệ của kết quả cũ: chỉ bỏ sân chưa duyệt.
    const approved = new Set(pitches.filter(p => p.moderationStatus === 'approved').map(p => p.pitchId));
    const expected = ab.foundIds.filter(id => approved.has(id)).sort();
    if (JSON.stringify(expected) !== JSON.stringify([...aa.foundIds].sort())) {
      throw new Error(`Kết quả tìm sân khác nhau với ${total} sân`);
    }
    rows.push({ total, hb, ha, ab, aa, leaked: ab.found - expected.length });
  });
}
await env.cleanup();

const pct = (b, a) => `${Math.round((1 - a / b) * 100)}%`;
let out = 'Số lượt đọc Firestore (tính phí) cho một lần mở màn hình\n\n';
out += '| Số sân | Trang chủ: trước | sau | giảm | Tìm sân trống: trước | sau | giảm | Sân chưa duyệt bị lộ (trước) |\n';
out += '|---:|---:|---:|---:|---:|---:|---:|---:|\n';
for (const r of rows) {
  out += `| ${r.total} | ${r.hb.reads} | ${r.ha.reads} | ${pct(r.hb.reads, r.ha.reads)} | ${r.ab.reads} | ${r.aa.reads} | ${pct(r.ab.reads, r.aa.reads)} | ${r.leaked} |\n`;
}
out += '\nThời gian trên emulator (ms, chỉ tham khảo — emulator chạy local, không có độ trễ mạng thật)\n\n';
out += '| Số sân | Trang chủ: trước | sau | Tìm sân trống: trước | sau |\n|---:|---:|---:|---:|---:|\n';
for (const r of rows) out += `| ${r.total} | ${r.hb.ms} | ${r.ha.ms} | ${r.ab.ms} | ${r.aa.ms} |\n`;
console.log(out);
const resultDir = new URL('../../docs/toi-uu/ket-qua/', import.meta.url);
mkdirSync(resultDir, { recursive: true });
writeFileSync(new URL('firestore_reads.md', resultDir), out);
