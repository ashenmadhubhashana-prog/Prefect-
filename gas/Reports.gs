/**
 * UniGuild — Dashboard Analytics, Reports, UTF-8 CSV Export & Google Drive Backup
 */

function getDashboardSnapshot_(guildId, dateKey) {
  const today = dateKey || todayDateKey_();
  const members = readGuildRows_('Members', guildId).filter(function (m) { return m.status === 'ACTIVE'; });
  const attendance = readGuildRows_('Attendance', guildId).filter(function (a) { return String(a.date_key) === today; });
  const requests = readGuildRows_('Join_Requests', guildId).filter(function (r) { return String(r.status) === 'PENDING'; });
  const houses = readGuildRows_('Houses', guildId).sort(function (a, b) { return Number(b.points) - Number(a.points); });
  const notices = readGuildRows_('Notices', guildId).sort(function (a, b) {
    if (String(b.pinned) === 'true' && String(a.pinned) !== 'true') return 1;
    if (String(a.pinned) === 'true' && String(b.pinned) !== 'true') return -1;
    return String(b.created_at).localeCompare(String(a.created_at));
  });
  const duties = readGuildRows_('Duty_Roster', guildId).filter(function (d) { return String(d.duty_date) === today; });

  const presentToday = attendance.filter(function (a) { return a.status === 'PRESENT'; }).length;
  const lateToday = attendance.filter(function (a) { return a.status === 'LATE'; }).length;
  const absentToday = Math.max(0, members.length - presentToday - lateToday);

  return {
    date_key: today,
    total_members: members.length,
    present_today: presentToday,
    late_today: lateToday,
    absent_today: absentToday,
    pending_requests: requests.length,
    duties_today: duties.length,
    houses: houses.slice(0, 8),
    latest_notices: notices.slice(0, 5),
    recent_attendance: attendance.slice(-10).reverse(),
  };
}

function buildReportData_(guildId, type, params) {
  const p = params || {};
  const t = String(type || 'DAILY').toUpperCase();
  const today = p.date_key || todayDateKey_();
  const month = p.month_key || currentMonthKey_();

  if (t === 'DAILY') {
    const rows = readGuildRows_('Attendance', guildId).filter(function (a) { return String(a.date_key) === today; });
    return {
      headers: ['Date', 'Admission No', 'Member', 'Grade', 'Class', 'House', 'Time', 'Status', 'Source'],
      rows: rows.map(function (a) {
        return [a.date_key, a.admission_no, a.member_name, a.grade, a.class_name, a.house_name, a.check_in_time, a.status, a.source];
      }),
    };
  }
  if (t === 'MONTHLY') {
    const rows = readGuildRows_('Attendance', guildId).filter(function (a) { return String(a.date_key).indexOf(month) === 0; });
    return {
      headers: ['Date', 'Admission No', 'Member', 'Grade', 'Class', 'House', 'Time', 'Status', 'Source'],
      rows: rows.map(function (a) {
        return [a.date_key, a.admission_no, a.member_name, a.grade, a.class_name, a.house_name, a.check_in_time, a.status, a.source];
      }),
    };
  }
  if (t === 'LATE') {
    const rows = readGuildRows_('Attendance', guildId).filter(function (a) { return String(a.status) === 'LATE'; });
    return {
      headers: ['Date', 'Admission No', 'Member', 'Grade', 'Class', 'House', 'Arrival Time', 'Source'],
      rows: rows.map(function (a) {
        return [a.date_key, a.admission_no, a.member_name, a.grade, a.class_name, a.house_name, a.check_in_time, a.source];
      }),
    };
  }
  if (t === 'INDIVIDUAL') {
    const memberId = String(p.member_id || '');
    const rows = readGuildRows_('Attendance', guildId).filter(function (a) {
      return !memberId || String(a.member_id) === memberId;
    });
    return {
      headers: ['Date', 'Admission No', 'Member', 'Time', 'Status', 'Source'],
      rows: rows.map(function (a) {
        return [a.date_key, a.admission_no, a.member_name, a.check_in_time, a.status, a.source];
      }),
    };
  }
  if (t === 'HOUSES') {
    const houses = readGuildRows_('Houses', guildId).sort(function (a, b) { return Number(b.points) - Number(a.points); });
    return {
      headers: ['House (SI)', 'House (EN)', 'Captain', 'Points'],
      rows: houses.map(function (h) {
        return [h.name_si, h.name_en, h.captain_name, h.points];
      }),
    };
  }
  if (t === 'DUTIES') {
    const rows = readGuildRows_('Duty_Attendance', guildId);
    return {
      headers: ['Date', 'Duty', 'Admission No', 'Member', 'Check In', 'Check Out', 'Duration (min)', 'Status'],
      rows: rows.map(function (d) {
        return [d.date_key, d.duty_title, d.admission_no, d.member_name, d.check_in_time, d.check_out_time, d.duration_minutes, d.status];
      }),
    };
  }
  if (t === 'AUDIT') {
    const rows = readGuildRows_('Audit_Logs', guildId).slice(-200).reverse();
    return {
      headers: ['Timestamp', 'Actor', 'Role', 'Action', 'Entity', 'Summary'],
      rows: rows.map(function (l) {
        return [l.created_at, l.actor_email, l.actor_role, l.action, l.entity_type, l.summary];
      }),
    };
  }
  throw new Error('Unsupported report type: ' + t);
}

function csvEscape_(value) {
  let s = String(value === undefined || value === null ? '' : value);
  if (/^[=+\-@\t\r]/.test(s)) s = "'" + s;
  if (/[",\n\r]/.test(s)) {
    return '"' + s.replace(/"/g, '""') + '"';
  }
  return s;
}

function toUtf8Csv_(report) {
  const lines = [report.headers.map(csvEscape_).join(',')];
  report.rows.forEach(function (r) {
    lines.push(r.map(csvEscape_).join(','));
  });
  // Prepend UTF-8 BOM so Sinhala Unicode opens cleanly in Microsoft Excel
  return '\uFEFF' + lines.join('\r\n');
}

function saveDriveBackup_(guildId, ctx) {
  const folders = DriveApp.getFoldersByName(UNIGUILD_CONFIG.BACKUP_FOLDER_NAME);
  const folder = folders.hasNext() ? folders.next() : DriveApp.createFolder(UNIGUILD_CONFIG.BACKUP_FOLDER_NAME);

  const backup = {
    schema_version: '2.0',
    exported_at: nowIso_(),
    guild_id: guildId,
    guild: ctx.guild,
    members: readGuildRows_('Members', guildId),
    join_requests: readGuildRows_('Join_Requests', guildId),
    houses: readGuildRows_('Houses', guildId),
    house_points: readGuildRows_('House_Points', guildId),
    attendance: readGuildRows_('Attendance', guildId),
    duty_roster: readGuildRows_('Duty_Roster', guildId),
    duty_attendance: readGuildRows_('Duty_Attendance', guildId),
    notices: readGuildRows_('Notices', guildId),
    audit_logs: readGuildRows_('Audit_Logs', guildId),
    settings: readGuildRows_('Settings', guildId),
  };

  const fileName = 'UniGuild_' + guildId + '_' + todayDateKey_() + '.json';
  const file = folder.createFile(fileName, JSON.stringify(backup, null, 2), MimeType.PLAIN_TEXT);
  writeAuditLog_(guildId, ctx.email, ctx.role, 'DRIVE_BACKUP', 'BACKUP', file.getId(), 'Saved JSON backup ' + fileName);
  return { ok: true, fileName: fileName, fileUrl: file.getUrl() };
}
