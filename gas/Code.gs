/**
 * UniGuild — Google Apps Script Web App Entry Point & Full Server-Side API
 * QR Code ONLY (zero NFC). Google Login verified server-side. MAX_GUILDS = 30.
 */

function doGet(e) {
  const tmpl = HtmlService.createTemplateFromFile('Index');
  tmpl.initialGuildId = (e && e.parameter && e.parameter.guild) ? String(e.parameter.guild) : '';
  tmpl.initialJoinCode = (e && e.parameter && e.parameter.code) ? String(e.parameter.code).toUpperCase() : '';
  return tmpl.evaluate()
    .setTitle('UniGuild — ශිෂ්‍ය නායක සංසද පද්ධතිය')
    .addMetaTag('viewport', 'width=device-width, initial-scale=1.0')
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
}

function include(filename) {
  return HtmlService.createHtmlOutputFromFile(filename).getContent();
}

function apiBootstrap(guildId) {
  const auth = requireAuth_();
  const memberships = getUserMemberships_(auth.email);
  const allGuilds = readRows_('Guilds');
  const approvedGuilds = allGuilds.filter(function (g) { return g.status === 'APPROVED'; });

  const result = {
    ok: true,
    email: auth.email,
    isSuperAdmin: auth.isSuperAdmin,
    maxGuilds: UNIGUILD_CONFIG.MAX_GUILDS,
    activeGuildCount: approvedGuilds.length,
    memberships: memberships,
    approvedGuilds: approvedGuilds.map(publicGuildSummary_),
    allGuilds: auth.isSuperAdmin ? allGuilds : [],
    activeGuild: null,
    activeRole: null,
    dashboard: null,
    members: [],
    cards: [],
    requests: [],
    houses: [],
    housePoints: [],
    duties: [],
    notices: [],
    settings: [],
  };

  if (guildId) {
    try {
      const ctx = requireGuildRole_(guildId, allGuildRoles_());
      result.activeGuild = ctx.guild;
      result.activeRole = ctx.role;
      result.dashboard = getDashboardSnapshot_(guildId);
      result.members = readGuildRows_('Members', guildId);
      result.houses = readGuildRows_('Houses', guildId).sort(function (a, b) { return Number(b.points) - Number(a.points); });
      result.housePoints = readGuildRows_('House_Points', guildId).slice(-50).reverse();
      result.duties = readGuildRows_('Duty_Roster', guildId).sort(function (a, b) { return String(b.duty_date).localeCompare(String(a.duty_date)); });
      result.notices = readGuildRows_('Notices', guildId).sort(function (a, b) { return String(b.created_at).localeCompare(String(a.created_at)); });
      result.settings = readGuildRows_('Settings', guildId);

      if (officerRoles_().indexOf(ctx.role) >= 0 || ctx.isSuperAdmin) {
        result.cards = readGuildRows_('Cards', guildId);
        result.requests = readGuildRows_('Join_Requests', guildId).sort(function (a, b) { return String(b.created_at).localeCompare(String(a.created_at)); });
      }
    } catch (err) {
      result.guildError = err.message;
    }
  }
  return result;
}

function publicGuildSummary_(g) {
  return {
    guild_id: g.guild_id,
    name_si: g.name_si,
    name_en: g.name_en,
    reg_number: g.reg_number,
    logo_url: g.logo_url,
    description: g.description,
    join_code: g.join_code,
    status: g.status,
    morning_cutoff: g.morning_cutoff,
  };
}

function apiRegisterGuild(data) {
  return withLock_(function () {
    const auth = requireAuth_();
    checkRateLimit_('reg_' + auth.email, 5, 300);
    const nameSi = String(data.name_si || '').trim();
    const nameEn = String(data.name_en || '').trim();
    const regNo = String(data.reg_number || '').trim();
    const adminName = String(data.admin_name || '').trim();
    const logoUrl = String(data.logo_url || '').trim();
    const desc = String(data.description || '').trim();
    const cutoff = /^\d{2}:\d{2}$/.test(String(data.morning_cutoff || '')) ? String(data.morning_cutoff) : UNIGUILD_CONFIG.DEFAULT_CUTOFF;

    if (nameEn.length < 2 || regNo.length < 2 || adminName.length < 2) {
      throw new Error('School name, registration number, and administrator name are required.');
    }

    const guildId = makeId_('GLD');
    const joinCode = makeJoinCode_();
    const guild = {
      guild_id: guildId,
      name_si: nameSi || nameEn,
      name_en: nameEn,
      reg_number: regNo,
      admin_name: adminName,
      admin_email: auth.email, // Verified Google Login email — never frontend supplied
      logo_url: logoUrl,
      description: desc,
      join_code: joinCode,
      status: 'PENDING',
      morning_cutoff: cutoff,
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    appendRow_('Guilds', guild);
    appendRow_('Users', {
      user_id: makeId_('USR'),
      guild_id: guildId,
      email: auth.email,
      display_name: adminName,
      role: UNIGUILD_CONFIG.ROLES.SCHOOL_ADMIN,
      status: 'ACTIVE',
      language: 'SI',
      member_id: '',
      created_at: nowIso_(),
      updated_at: nowIso_(),
    });
    setGuildSetting_(guildId, 'morning_cutoff', cutoff, auth.email);
    writeAuditLog_(guildId, auth.email, 'SCHOOL_ADMIN', 'GUILD_REGISTERED', 'GUILD', guildId, 'Registered school guild ' + nameEn + ' (' + joinCode + ')');
    return { ok: true, guild: guild };
  });
}

function apiSetGuildStatus(guildId, status) {
  return withLock_(function () {
    const auth = requireSuperAdmin_();
    const targetStatus = String(status || '').toUpperCase();
    if (['APPROVED', 'PENDING', 'SUSPENDED', 'REJECTED'].indexOf(targetStatus) === -1) {
      throw new Error('Invalid guild status.');
    }
    const guilds = readRows_('Guilds');
    const target = guilds.find(function (g) { return String(g.guild_id) === String(guildId); });
    if (!target) throw new Error('Guild not found.');

    if (targetStatus === 'APPROVED' && String(target.status) !== 'APPROVED') {
      const approvedCount = guilds.filter(function (g) { return g.status === 'APPROVED'; }).length;
      if (approvedCount >= UNIGUILD_CONFIG.MAX_GUILDS) {
        throw new Error('MAX_GUILDS limit (' + UNIGUILD_CONFIG.MAX_GUILDS + ') reached. Suspend an inactive guild first.');
      }
    }
    const updated = updateRowByKey_('Guilds', 'guild_id', guildId, {
      status: targetStatus,
      updated_at: nowIso_(),
    });
    writeAuditLog_(guildId, auth.email, 'SUPER_ADMIN', 'GUILD_STATUS_' + targetStatus, 'GUILD', guildId, 'Status changed to ' + targetStatus);
    return { ok: true, guild: updated };
  });
}

function apiLookupJoinCode(code) {
  requireAuth_();
  const clean = String(code || '').trim().toUpperCase();
  const guilds = readRows_('Guilds');
  const hit = guilds.find(function (g) { return String(g.join_code).toUpperCase() === clean; });
  return { ok: true, guild: hit ? publicGuildSummary_(hit) : null };
}

function apiSubmitJoinRequest(data) {
  return withLock_(function () {
    const auth = requireAuth_();
    const guildId = String(data.guild_id || '').trim();
    const guilds = readRows_('Guilds');
    const guild = guilds.find(function (g) { return String(g.guild_id) === guildId && g.status === 'APPROVED'; });
    if (!guild) throw new Error('School guild is not active or not found.');

    const adm = String(data.admission_no || '').trim();
    const nameEn = String(data.full_name_en || '').trim();
    const nameSi = String(data.full_name_si || '').trim();
    const grade = String(data.grade || '').trim();
    const className = String(data.class_name || '').trim();
    if (!adm || !nameEn || !grade) {
      throw new Error('Admission number, name, and grade are required.');
    }

    const req = {
      request_id: makeId_('REQ'),
      guild_id: guildId,
      applicant_email: auth.email,
      admission_no: adm,
      full_name_si: nameSi || nameEn,
      full_name_en: nameEn,
      grade: grade,
      class_name: className,
      requested_role: UNIGUILD_CONFIG.ROLES.PREFECT,
      house_name: String(data.house_name || '').trim(),
      notes: String(data.notes || '').trim(),
      status: 'PENDING',
      reviewed_by: '',
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    appendRow_('Join_Requests', req);
    writeAuditLog_(guildId, auth.email, 'APPLICANT', 'JOIN_REQUEST_CREATED', 'JOIN_REQUEST', req.request_id, nameEn + ' applied (' + adm + ')');
    return { ok: true, request: req };
  });
}

function apiReviewJoinRequest(guildId, requestId, approve) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    const requests = readGuildRows_('Join_Requests', guildId);
    const req = requests.find(function (r) { return String(r.request_id) === String(requestId); });
    if (!req) throw new Error('Join request not found.');
    if (String(req.status) !== 'PENDING') throw new Error('Request already reviewed.');

    const newStatus = approve ? 'APPROVED' : 'REJECTED';
    updateRowByKey_('Join_Requests', 'request_id', requestId, {
      status: newStatus,
      reviewed_by: ctx.email,
      updated_at: nowIso_(),
    });

    if (approve) {
      const memberId = makeId_('MEM');
      appendRow_('Members', {
        member_id: memberId,
        guild_id: guildId,
        admission_no: req.admission_no,
        full_name_si: req.full_name_si,
        full_name_en: req.full_name_en,
        grade: req.grade,
        class_name: req.class_name,
        role: UNIGUILD_CONFIG.ROLES.PREFECT,
        house_id: '',
        house_name: req.house_name,
        email: req.applicant_email,
        qr_card_id: '',
        points: 0,
        status: 'ACTIVE',
        notes: req.notes,
        created_at: nowIso_(),
        updated_at: nowIso_(),
      });
      appendRow_('Users', {
        user_id: makeId_('USR'),
        guild_id: guildId,
        email: String(req.applicant_email).toLowerCase(),
        display_name: req.full_name_si || req.full_name_en,
        role: UNIGUILD_CONFIG.ROLES.PREFECT,
        status: 'ACTIVE',
        language: 'SI',
        member_id: memberId,
        created_at: nowIso_(),
        updated_at: nowIso_(),
      });
      issueOrRotateCardInternal_(guildId, memberId, ctx.email, ctx.role, UNIGUILD_CONFIG.CARD_EXPIRY_DAYS);
    }

    writeAuditLog_(guildId, ctx.email, ctx.role, 'JOIN_REQUEST_' + newStatus, 'JOIN_REQUEST', requestId, req.full_name_en + ' -> ' + newStatus);
    return { ok: true, status: newStatus };
  });
}

function apiSaveMember(guildId, data) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    const memberId = String(data.member_id || '').trim();
    const adm = String(data.admission_no || '').trim();
    const nameEn = String(data.full_name_en || '').trim();
    const nameSi = String(data.full_name_si || '').trim();
    const grade = String(data.grade || '').trim();
    const className = String(data.class_name || '').trim();
    const role = allGuildRoles_().indexOf(data.role) >= 0 ? data.role : UNIGUILD_CONFIG.ROLES.PREFECT;
    const houseName = String(data.house_name || '').trim();
    const email = String(data.email || '').trim().toLowerCase();
    const notes = String(data.notes || '').trim();

    if (!adm || !nameEn || !grade) {
      throw new Error('Admission number, full name, and grade are required.');
    }

    if (memberId) {
      const updated = updateRowByKey_('Members', 'member_id', memberId, {
        admission_no: adm,
        full_name_si: nameSi || nameEn,
        full_name_en: nameEn,
        grade: grade,
        class_name: className,
        role: role,
        house_name: houseName,
        email: email,
        notes: notes,
        updated_at: nowIso_(),
      });
      if (!updated) throw new Error('Member not found.');
      writeAuditLog_(guildId, ctx.email, ctx.role, 'MEMBER_UPDATED', 'MEMBER', memberId, 'Updated ' + nameEn);
      return { ok: true, member: updated };
    }

    const newId = makeId_('MEM');
    const member = {
      member_id: newId,
      guild_id: guildId,
      admission_no: adm,
      full_name_si: nameSi || nameEn,
      full_name_en: nameEn,
      grade: grade,
      class_name: className,
      role: role,
      house_id: String(data.house_id || ''),
      house_name: houseName,
      email: email,
      qr_card_id: '',
      points: 0,
      status: 'ACTIVE',
      notes: notes,
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    appendRow_('Members', member);
    const card = issueOrRotateCardInternal_(guildId, newId, ctx.email, ctx.role, UNIGUILD_CONFIG.CARD_EXPIRY_DAYS);
    member.qr_card_id = card.card_id;
    writeAuditLog_(guildId, ctx.email, ctx.role, 'MEMBER_CREATED', 'MEMBER', newId, 'Added ' + nameEn + ' (' + adm + ')');
    return { ok: true, member: member, card: card };
  });
}

function apiDeleteMember(guildId, memberId) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    const deleted = deleteRowByKey_('Members', 'member_id', memberId, guildId);
    if (!deleted) throw new Error('Member not found.');
    writeAuditLog_(guildId, ctx.email, ctx.role, 'MEMBER_DELETED', 'MEMBER', memberId, 'Removed member ' + memberId);
    return { ok: true };
  });
}

function apiSaveHouse(guildId, data) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    const house = {
      house_id: makeId_('HSE'),
      guild_id: guildId,
      name_si: String(data.name_si || data.name_en || '').trim(),
      name_en: String(data.name_en || '').trim(),
      color_hex: String(data.color_hex || '#0b5d34').trim(),
      captain_name: String(data.captain_name || '').trim(),
      points: 0,
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    if (!house.name_en) throw new Error('House name is required.');
    appendRow_('Houses', house);
    writeAuditLog_(guildId, ctx.email, ctx.role, 'HOUSE_CREATED', 'HOUSE', house.house_id, 'Added house ' + house.name_en);
    return { ok: true, house: house };
  });
}

function apiAdjustHousePoints(guildId, houseId, memberId, delta, reason) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, officerRoles_());
    const d = parseInt(delta, 10);
    const cleanReason = String(reason || '').trim();
    if (!d || d < -500 || d > 500 || cleanReason.length < 2) {
      throw new Error('Points must be between -500 and +500 (non-zero) with a valid reason.');
    }
    const houses = readGuildRows_('Houses', guildId);
    const house = houses.find(function (h) { return String(h.house_id) === String(houseId); });
    if (!house) throw new Error('House not found.');

    const newTotal = Number(house.points || 0) + d;
    updateRowByKey_('Houses', 'house_id', houseId, { points: newTotal, updated_at: nowIso_() });

    let memberName = '';
    if (memberId) {
      const m = readGuildRows_('Members', guildId).find(function (x) { return String(x.member_id) === String(memberId); });
      if (m) {
        memberName = m.full_name_si || m.full_name_en;
        updateRowByKey_('Members', 'member_id', memberId, { points: Number(m.points || 0) + d, updated_at: nowIso_() });
      }
    }

    appendRow_('House_Points', {
      point_log_id: makeId_('PTS'),
      guild_id: guildId,
      house_id: houseId,
      house_name: house.name_si || house.name_en,
      member_id: memberId || '',
      member_name: memberName,
      delta: d,
      reason: cleanReason,
      awarded_by: ctx.email,
      created_at: nowIso_(),
    });
    writeAuditLog_(guildId, ctx.email, ctx.role, 'HOUSE_POINTS', 'HOUSE', houseId, (d > 0 ? '+' : '') + d + ' pts: ' + cleanReason);
    return { ok: true, points: newTotal };
  });
}

function apiSaveDuty(guildId, data) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, officerRoles_());
    const duty = {
      duty_id: makeId_('DTY'),
      guild_id: guildId,
      title_si: String(data.title_si || data.title_en || '').trim(),
      title_en: String(data.title_en || '').trim(),
      location: String(data.location || 'Main Gate').trim(),
      duty_date: String(data.duty_date || todayDateKey_()).trim(),
      start_time: String(data.start_time || '07:00').trim(),
      end_time: String(data.end_time || '08:30').trim(),
      duty_type: String(data.duty_type || 'SPECIAL').toUpperCase(),
      assigned_member_ids: String(data.assigned_member_ids || '').trim(),
      created_by: ctx.email,
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    if (!duty.title_en) throw new Error('Duty title is required.');
    appendRow_('Duty_Roster', duty);
    writeAuditLog_(guildId, ctx.email, ctx.role, 'DUTY_CREATED', 'DUTY', duty.duty_id, 'Created duty ' + duty.title_en);
    return { ok: true, duty: duty };
  });
}

function apiSaveNotice(guildId, data) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, officerRoles_());
    const notice = {
      notice_id: makeId_('NTC'),
      guild_id: guildId,
      title_si: String(data.title_si || data.title_en || '').trim(),
      title_en: String(data.title_en || '').trim(),
      body_si: String(data.body_si || data.body_en || '').trim(),
      body_en: String(data.body_en || '').trim(),
      priority: String(data.priority || 'NORMAL').toUpperCase(),
      pinned: Boolean(data.pinned),
      author_email: ctx.email,
      author_name: ctx.email.split('@')[0],
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    if (!notice.title_en || !notice.body_en) throw new Error('Notice title and body are required.');
    appendRow_('Notices', notice);
    writeAuditLog_(guildId, ctx.email, ctx.role, 'NOTICE_CREATED', 'NOTICE', notice.notice_id, 'Published ' + notice.title_en);
    return { ok: true, notice: notice };
  });
}

function apiDeleteNotice(guildId, noticeId) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    deleteRowByKey_('Notices', 'notice_id', noticeId, guildId);
    writeAuditLog_(guildId, ctx.email, ctx.role, 'NOTICE_DELETED', 'NOTICE', noticeId, 'Deleted notice');
    return { ok: true };
  });
}

function apiSaveSettings(guildId, data) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    const cutoff = /^\d{2}:\d{2}$/.test(String(data.morning_cutoff || '')) ? String(data.morning_cutoff) : UNIGUILD_CONFIG.DEFAULT_CUTOFF;
    updateRowByKey_('Guilds', 'guild_id', guildId, {
      name_si: String(data.name_si || ctx.guild.name_si).trim(),
      name_en: String(data.name_en || ctx.guild.name_en).trim(),
      description: String(data.description || ctx.guild.description).trim(),
      morning_cutoff: cutoff,
      updated_at: nowIso_(),
    });
    setGuildSetting_(guildId, 'morning_cutoff', cutoff, ctx.email);
    writeAuditLog_(guildId, ctx.email, ctx.role, 'SETTINGS_UPDATED', 'GUILD', guildId, 'Cutoff set to ' + cutoff);
    return { ok: true };
  });
}

function apiVerifyQrScan(payload) {
  return withLock_(function () {
    const ctx = requireGuildRole_(payload.guild_id, officerRoles_());
    checkRateLimit_('scan_' + ctx.email, 120, 60);
    return verifyAndRecordQrScanInternal_(ctx, payload);
  });
}

function apiSyncOfflineScans(guildId, events) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, officerRoles_());
    const list = Array.isArray(events) ? events : [];
    const results = list.map(function (ev) {
      ev.guild_id = guildId;
      ev.source = 'OFFLINE_SYNC';
      return verifyAndRecordQrScanInternal_(ctx, ev);
    });
    return { ok: true, results: results };
  });
}

function apiRotateCard(guildId, memberId) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    return { ok: true, card: issueOrRotateCardInternal_(guildId, memberId, ctx.email, ctx.role, UNIGUILD_CONFIG.CARD_EXPIRY_DAYS) };
  });
}

function apiRevokeCard(guildId, cardId, revoked) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    const status = revoked ? 'REVOKED' : 'ACTIVE';
    const updated = updateRowByKey_('Cards', 'card_id', cardId, {
      status: status,
      revoked_by: revoked ? ctx.email : '',
      updated_at: nowIso_(),
    });
    writeAuditLog_(guildId, ctx.email, ctx.role, 'CARD_' + status, 'CARD', cardId, 'Set card ' + status);
    return { ok: true, card: updated };
  });
}

function apiGetReport(guildId, type, params) {
  const ctx = requireGuildRole_(guildId, type === 'AUDIT' ? adminRoles_() : officerRoles_());
  return { ok: true, report: buildReportData_(ctx.guild.guild_id, type, params) };
}

function apiExportCsv(guildId, type, params) {
  const ctx = requireGuildRole_(guildId, type === 'AUDIT' ? adminRoles_() : officerRoles_());
  const report = buildReportData_(ctx.guild.guild_id, type, params);
  return {
    ok: true,
    filename: 'UniGuild_' + guildId + '_' + String(type).toLowerCase() + '_' + todayDateKey_() + '.csv',
    csv: toUtf8Csv_(report),
  };
}

function apiBackupToDrive(guildId) {
  return withLock_(function () {
    const ctx = requireGuildRole_(guildId, adminRoles_());
    return saveDriveBackup_(guildId, ctx);
  });
}
