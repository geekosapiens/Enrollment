// Paste into Extensions > Apps Script of your Google Sheet.
// Deploy > New deployment > Web app > Execute as: Me, Access: Anyone.
const TOKEN = 'CHANGE_ME_TO_A_LONG_RANDOM_STRING';
const HEADERS = ['Enrolment ID', 'Enrolment Date/Time', 'Name', 'Gender',
                 'Date of Birth', 'Mobile', 'Document Type', 'Added At'];

function doPost(e) {
  try {
    const d = JSON.parse(e.postData.contents);
    if (d.token !== TOKEN) return out({ ok: false, error: 'bad token' });

    const sh = SpreadsheetApp.getActiveSpreadsheet().getSheets()[0];
    if (sh.getLastRow() === 0) sh.appendRow(HEADERS);

    const id = String(d['Enrolment ID']);
    const n = sh.getLastRow() - 1;
    if (n > 0) {
      const ids = sh.getRange(2, 1, n, 1).getValues().flat().map(String);
      if (ids.includes(id)) return out({ ok: true, duplicate: true });
    }

    // Force text so mobile numbers / dates aren't mangled by Sheets
    const row = HEADERS.slice(0, 7).map(h => "'" + (d[h] || ''));
    row.push(new Date());
    sh.appendRow(row);
    return out({ ok: true });
  } catch (err) {
    return out({ ok: false, error: String(err) });
  }
}

function out(o) {
  return ContentService.createTextOutput(JSON.stringify(o))
    .setMimeType(ContentService.MimeType.JSON);
}
