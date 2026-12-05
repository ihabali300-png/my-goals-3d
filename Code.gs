// أهدافي 3D — Apps Script (اربطه بشيت جديد: Extensions → Apps Script)
const TOKEN = 'goals3d-ihab';
const SHEET_ID = ''; // لو السكريبت مستقل حط ID الشيت هنا
const book_ = () => SHEET_ID ? SpreadsheetApp.openById(SHEET_ID) : SpreadsheetApp.getActive();
function sh_(name, head) {
  const ss = book_();
  let s = ss.getSheetByName(name);
  if (!s) { s = ss.insertSheet(name); s.appendRow(head); s.setFrozenRows(1); s.setRightToLeft(true); }
  return s;
}
const entries_ = () => sh_('الادخار', ['id', 'التاريخ', 'المبلغ (ريال)', 'ملاحظة']);
const settings_ = () => sh_('الإعدادات', ['المفتاح', 'القيمة']);
function out_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
function doGet() { entries_(); settings_(); return out_({ ok: true, msg: 'شغال' }); }
function findRow_(s, id) {
  const ids = s.getRange(1, 1, s.getLastRow(), 1).getDisplayValues();
  for (let i = 1; i < ids.length; i++) if (ids[i][0] === String(id)) return i + 1;
  return 0;
}
function doPost(e) {
  const lock = LockService.getScriptLock(); lock.waitLock(20000);
  try {
    const b = JSON.parse(e.postData.contents || '{}');
    if (b.token !== TOKEN) return out_({ ok: false, error: 'token' });
    const s = entries_(), x = b.entry || {};
    const row = () => ["'" + x.id, "'" + x.date, Number(x.amount) || 0, "'" + (x.note || '')];
    switch (b.action) {
      case 'save': if (!findRow_(s, x.id)) s.appendRow(row()); return out_({ ok: true });
      case 'update': { const r = findRow_(s, x.id); if (r) s.getRange(r, 1, 1, 4).setValues([row()]); else s.appendRow(row()); return out_({ ok: true }); }
      case 'delete': { const r = findRow_(s, x.id); if (r) s.deleteRow(r); return out_({ ok: true }); }
      case 'settings': {
        const st = settings_(); st.getRange(2, 1, Math.max(1, st.getLastRow()), 2).clearContent();
        const rows = Object.keys(b.settings || {}).map(k => [k, b.settings[k]]);
        if (rows.length) st.getRange(2, 1, rows.length, 2).setValues(rows);
        return out_({ ok: true });
      }
      case 'list': {
        const v = s.getDataRange().getDisplayValues().slice(1).filter(r => r[0]);
        const st = settings_().getDataRange().getValues().slice(1).filter(r => r[0] !== '');
        const set = {}; st.forEach(r => set[r[0]] = (typeof r[1] === 'boolean' || typeof r[1] === 'number') ? r[1] : (r[1] === 'TRUE' ? true : r[1] === 'FALSE' ? false : (isNaN(+r[1]) ? r[1] : +r[1])));
        return out_({ ok: true, entries: v.map(r => ({ id: r[0], date: r[1], amount: +String(r[2]).replace(/,/g, ''), note: r[3] })), settings: set });
      }
      default: return out_({ ok: false, error: 'unknown action' });
    }
  } catch (err) { return out_({ ok: false, error: String(err) }); }
  finally { lock.releaseLock(); }
}
