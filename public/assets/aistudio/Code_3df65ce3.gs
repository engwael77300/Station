/**
 * إدارة محطة الوقود — Google Apps Script Web App
 * - doGet : يعرض الواجهة (index.html)
 * - doPost: واجهة API اختيارية (init / load / save) محمية برمز API_TOKEN
 * - apiLoad / apiSave : تُستدعى من الواجهة عبر google.script.run
 *
 * مصدر الحقيقة: ورقة Data (JSON مقسّم على صفوف) ويُعاد منها بناء التطبيق.
 * بقية الأوراق (الورديات، العملاء، ...) جداول تقارير تُعاد كتابتها عند كل حفظ.
 * لا تعدّل الأوراق يدوياً؛ أي تعديل فيها لا يعود إلى التطبيق ويُستبدل عند الحفظ التالي.
 */

const SHEET_NAMES = {
  data: 'Data',
  shifts: 'الورديات',
  lines: 'تفاصيل الخراطيم',
  open: 'ورديات مفتوحة',
  cust: 'العملاء',
  tx: 'حركات العملاء',
  exp: 'المصروفات',
  daily: 'ملخص يومي',
  set: 'الإعدادات'
};
const CHUNK = 40000; // الحد الأقصى لخلية Google Sheets هو 50000 حرف

/* ───────── عرض الواجهة ───────── */
function doGet(e) {
  const r = String((e && e.parameter && e.parameter.r) || '');
  const t = HtmlService.createTemplateFromFile('index');
  t.initR = /^[0-9a-z-]{0,60}$/.test(r) ? r : '';   // رمز التحقق القادم من QR
  t.webUrl = ScriptApp.getService().getUrl();
  return t.evaluate()
    .setTitle('إدارة محطة الوقود')
    .addMetaTag('viewport', 'width=device-width, initial-scale=1')
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
}

/* ───────── واجهة API اختيارية (طلبات POST من خارج التطبيق) ─────────
 * body: {"token":"...","action":"init|load|save","data":{...}|"json","baseRev":0}
 * يجب ضبط الخاصية API_TOKEN في Project Settings → Script properties.
 */
function doPost(e) {
  let out;
  try {
    const b = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    const tok = PropertiesService.getScriptProperties().getProperty('API_TOKEN');
    if (!tok || b.token !== tok) throw new Error('unauthorized');
    if (b.action === 'init') {
      out = { ok: true, sheetUrl: getSS_().getUrl() };
    } else if (b.action === 'load') {
      out = Object.assign({ ok: true }, apiLoad());
    } else if (b.action === 'save') {
      out = apiSave(typeof b.data === 'string' ? b.data : JSON.stringify(b.data), b.baseRev);
    } else {
      throw new Error('unknown action');
    }
  } catch (err) {
    out = { ok: false, error: String(err && err.message || err) };
  }
  return ContentService.createTextOutput(JSON.stringify(out)).setMimeType(ContentService.MimeType.JSON);
}

/* شغّلها مرة واحدة من المحرر لمنح الصلاحيات وإنشاء الجداول */
function setup() {
  const ss = getSS_();
  Logger.log('Spreadsheet: ' + ss.getUrl());
}

/* ───────── دوال تستدعيها الواجهة (google.script.run) ───────── */
function apiLoad() {
  const ss = getSS_();
  return {
    rev: Number(PropertiesService.getScriptProperties().getProperty('REV')) || 0,
    data: readData_(ss),
    sheetUrl: ss.getUrl()
  };
}

function apiSave(json, baseRev) {
  let S;
  try { S = JSON.parse(json); } catch (e) { throw new Error('بيانات غير صالحة'); }
  if (!S || !Array.isArray(S.sh) || !Array.isArray(S.cu) || !Array.isArray(S.ex)) {
    throw new Error('بنية البيانات غير صحيحة');
  }
  const lock = LockService.getScriptLock();
  lock.waitLock(28000);
  try {
    const props = PropertiesService.getScriptProperties();
    const cur = Number(props.getProperty('REV')) || 0;
    if (baseRev != null && cur > 0 && Number(baseRev) !== cur) {
      return { ok: false, conflict: true, rev: cur, data: readData_(getSS_()) };
    }
    const ss = getSS_();
    writeData_(ss, json);
    writeReports_(ss, S);
    const rev = cur + 1;
    props.setProperty('REV', String(rev));
    return { ok: true, rev: rev };
  } finally {
    lock.releaseLock();
  }
}

/* ───────── الجداول ───────── */
function getSS_() {
  const p = PropertiesService.getScriptProperties();
  let ss = null;
  try { ss = SpreadsheetApp.getActiveSpreadsheet(); } catch (e) {}
  if (!ss) {
    const id = p.getProperty('SPREADSHEET_ID');
    if (id) { try { ss = SpreadsheetApp.openById(id); } catch (e) {} }
  }
  if (!ss) {
    ss = SpreadsheetApp.create('إدارة محطة الوقود');
    p.setProperty('SPREADSHEET_ID', ss.getId());
  }
  ensureSheets_(ss);
  return ss;
}

function ensureSheets_(ss) {
  let created = false;
  Object.keys(SHEET_NAMES).forEach(function (k) {
    if (!ss.getSheetByName(SHEET_NAMES[k])) {
      const sh = ss.insertSheet(SHEET_NAMES[k]);
      if (k === 'data') sh.hideSheet();
      created = true;
    }
  });
  if (created) {
    ['Sheet1', 'ورقة1'].forEach(function (n) {
      const d = ss.getSheetByName(n);
      if (d && d.getLastRow() === 0 && ss.getSheets().length > 1) ss.deleteSheet(d);
    });
  }
}

function writeData_(ss, json) {
  const sh = ss.getSheetByName(SHEET_NAMES.data);
  sh.clearContents();
  const rows = [];
  for (let i = 0; i < json.length; i += CHUNK) rows.push([json.substr(i, CHUNK)]);
  if (!rows.length) rows.push(['']);
  const rg = sh.getRange(1, 1, rows.length, 1);
  rg.setNumberFormat('@');            // نص صرف حتى لا تُفسَّر البيانات كصيغ
  rg.setValues(rows);
}

function readData_(ss) {
  const sh = ss.getSheetByName(SHEET_NAMES.data);
  const n = sh.getLastRow();
  if (n < 1) return '';
  return sh.getRange(1, 1, n, 1).getValues().map(function (r) { return r[0]; }).join('');
}

function t_(v) {                       // حماية من حقن الصيغ في الخلايا النصية
  return (typeof v === 'string' && /^[=+\-@]/.test(v)) ? "'" + v : v;
}

function put_(ss, key, header, rows) {
  const sh = ss.getSheetByName(SHEET_NAMES[key]);
  sh.clearContents();
  const all = [header].concat(rows);
  sh.getRange(1, 1, all.length, header.length).setValues(all);
  sh.setFrozenRows(1);
  sh.getRange(1, 1, 1, header.length).setFontWeight('bold').setBackground('#0f4c5c').setFontColor('#ffffff');
  sh.setRightToLeft(true);
}

function writeReports_(ss, S) {
  const num = function (v) { return Number(v) || 0; };
  const allTx = [];
  (S.cu || []).forEach(function (c) {
    (c.tx || []).forEach(function (t, i) { allTx.push({ c: c, t: t, i: i }); });
  });
  const shiftBy = {};
  (S.sh || []).concat(S.ow || []).forEach(function (x) { shiftBy[x.id] = x; });
  const tsum = function (id, k) {
    if (id == null) return 0;
    return allTx.reduce(function (s, o) { return s + (o.t.sid == id && o.t.k === k ? num(o.t.a) : 0); }, 0);
  };
  const mat = function (t) { return t === 'p' ? 'بترول' : (t === 'd' ? 'ديزل' : ''); };

  // الورديات المقفلة
  put_(ss, 'shifts',
    ['رقم الوردية', 'التاريخ', 'العامل', 'الماكينات', 'لترات بترول', 'لترات ديزل', 'مبلغ بترول', 'مبلغ ديزل', 'إجمالي المبيعات', 'آجل', 'سداد مستلم', 'المطلوب من العامل'],
    (S.sh || []).map(function (x) {
      const c = tsum(x.id, 'w'), p = tsum(x.id, 'p');
      return [x.id || '', x.d, t_(x.w || ''), (x.ms || []).join(' ، '), num(x.pl), num(x.dl), num(x.pa), num(x.da), num(x.a), c, p, num(x.a) - c + p];
    }));

  // تفاصيل كل خرطوم
  const lines = [];
  (S.sh || []).forEach(function (x) {
    Object.keys(x.nz || {}).forEach(function (k) {
      const n = x.nz[k];
      lines.push([x.id || '', x.d, t_(x.w || ''), k, (k[0] === 'P' ? 'ماكينة بترول ' : 'ماكينة ديزل ') + k[1], Number(k.slice(2)) + 1, k[0] === 'P' ? 'بترول' : 'ديزل', num(n.l), num(n.a)]);
    });
  });
  put_(ss, 'lines', ['رقم الوردية', 'التاريخ', 'العامل', 'مفتاح الخرطوم', 'الماكينة', 'رقم الخرطوم', 'المادة', 'اللترات', 'المبلغ'], lines);

  // الورديات المفتوحة
  put_(ss, 'open', ['رقم الوردية', 'تاريخ الفتح', 'العامل', 'الماكينات'],
    (S.ow || []).map(function (o) { return [o.id, o.d, t_(o.w || ''), (o.ms || []).join(' ، ')]; }));

  // العملاء
  put_(ss, 'cust', ['رقم العميل', 'الاسم', 'إجمالي السحب الآجل', 'إجمالي السداد', 'المستحق'],
    (S.cu || []).map(function (c) {
      const w = (c.tx || []).reduce(function (s, t) { return s + (t.k === 'w' ? num(t.a) : 0); }, 0);
      const p = (c.tx || []).reduce(function (s, t) { return s + (t.k === 'p' ? num(t.a) : 0); }, 0);
      return [c.id, t_(c.n || ''), w, p, w - p];
    }));

  // حركات العملاء
  put_(ss, 'tx', ['رقم العميل', 'العميل', '#', 'التاريخ', 'النوع', 'المادة', 'الماكينة', 'اللترات', 'المبلغ', 'رقم الوردية', 'العامل'],
    allTx.map(function (o) {
      const t = o.t, sh = t.sid ? shiftBy[t.sid] : null;
      return [o.c.id, t_(o.c.n || ''), o.i + 1, t.d, t.k === 'w' ? 'سحب آجل' : 'سداد', mat(t.t), t.m || '', num(t.l), num(t.a), t.sid || '', sh ? t_(sh.w || '') : ''];
    }));

  // المصروفات
  put_(ss, 'exp', ['#', 'التاريخ', 'البيان', 'المبلغ'],
    (S.ex || []).map(function (x, i) { return [i + 1, x.d, t_(x.n || ''), num(x.a)]; }));

  // ملخص يومي
  const days = {};
  const day = function (d) { return days[d] || (days[d] = { s: 0, c: 0, p: 0, e: 0 }); };
  (S.sh || []).forEach(function (x) { day(x.d).s += num(x.a); });
  allTx.forEach(function (o) { if (o.t.k === 'w') day(o.t.d).c += num(o.t.a); else day(o.t.d).p += num(o.t.a); });
  (S.ex || []).forEach(function (x) { day(x.d).e += num(x.a); });
  put_(ss, 'daily', ['التاريخ', 'إجمالي المبيعات', 'آجل', 'مبيعات نقدية', 'سداد العملاء', 'المصروفات', 'صافي النقد'],
    Object.keys(days).sort().map(function (d) {
      const v = days[d];
      return [d, v.s, v.c, v.s - v.c, v.p, v.e, v.s - v.c + v.p - v.e];
    }));

  // الإعدادات والعدادات
  const set = [
    ['اسم المحطة', t_(S.st || '')],
    ['سعر لتر البترول', num(S.pr && S.pr.p)],
    ['سعر لتر الديزل', num(S.pr && S.pr.d)],
    ['آخر نسخة احتياطية', S.bk || ''],
    ['آخر تحديث للجدول', new Date()]
  ];
  Object.keys(S.m || {}).sort().forEach(function (k) { set.push(['آخر قراءة عداد ' + k, num(S.m[k])]); });
  put_(ss, 'set', ['المفتاح', 'القيمة'], set);
}
