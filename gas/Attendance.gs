/**
 * UniGuild — QR Attendance, Duty Check-in/out & Card Lifecycle (QR ONLY, ZERO NFC)
 * QR codes contain ONLY random opaque tokens (UGT-<24 chars>). ZERO personal info inside QR.
 */

function issueOrRotateCardInternal_(guildId, memberId, actorEmail, actorRole, expiryDays) {
  const now = new Date();
  const exp = new Date(now.getTime() + (Number(expiryDays || UNIGUILD_CONFIG.CARD_EXPIRY_DAYS) * 86400000));

  // Revoke any previously active cards for this member
  const existingCards = readGuildRows_('Cards', guildId);
  existingCards.forEach(function (c) {
    if (String(c.member_id) === String(memberId) && String(c.status) === 'ACTIVE') {
      updateRowByKey_('Cards', 'card_id', c.card_id, {
        status: 'REVOKED',
        revoked_by: actorEmail,
        updated_at: nowIso_(),
      });
    }
  });

  const cardId = makeId_('CRD');
  const token = generateSecureToken_();
  const card = {
    card_id: cardId,
    guild_id: guildId,
    member_id: memberId,
    secure_token: token,
    status: 'ACTIVE',
    issued_at: now.toISOString(),
    expires_at: exp.toISOString(),
    revoked_by: '',
    updated_at: now.toISOString(),
  };
  appendRow_('Cards', card);
  updateRowByKey_('Members', 'member_id', memberId, {
    qr_card_id: cardId,
    updated_at: now.toISOString(),
  });
  writeAuditLog_(guildId, actorEmail, actorRole, 'CARD_ISSUED', 'CARD', cardId, 'Issued opaque QR token for member ' + memberId);
  return card;
}

function verifyAndRecordQrScanInternal_(ctx, payload) {
  const guildId = String(payload.guild_id || '').trim();
  const rawToken = String(payload.token || '').trim().toUpperCase();
  const mode = String(payload.mode || 'MORNING').toUpperCase(); // MORNING or SPECIAL_DUTY
  const dutyId = String(payload.duty_id || '').trim();
  const source = String(payload.source || 'QR').toUpperCase();
  const clientEventId = String(payload.client_event_id || '').trim();
  const scanMs = payload.scan_time_ms ? Number(payload.scan_time_ms) : Date.now();
  const dateKey = payload.date_key || Utilities.formatDate(new Date(scanMs), UNIGUILD_CONFIG.TIMEZONE, 'yyyy-MM-dd');
  const timeText = formatTimeColombo_(scanMs);

  if (!isValidTokenFormat_(rawToken)) {
    return { ok: false, level: 'ERROR', message: 'Invalid QR token format. Expected opaque UGT-... token.' };
  }

  // Strictly lookup inside active guild_id partition
  const cards = readGuildRows_('Cards', guildId);
  const card = cards.find(function (c) {
    return String(c.secure_token).toUpperCase() === rawToken;
  });
  if (!card) {
    return { ok: false, level: 'ERROR', message: 'QR token not recognized in this school guild.' };
  }
  if (String(card.status) !== 'ACTIVE') {
    return { ok: false, level: 'ERROR', message: 'This QR card has been revoked. Please contact a Teacher or School Admin.' };
  }
  if (card.expires_at && new Date(card.expires_at).getTime() < scanMs) {
    return { ok: false, level: 'ERROR', message: 'This QR card has expired. Please issue a new card.' };
  }

  const members = readGuildRows_('Members', guildId);
  const member = members.find(function (m) { return String(m.member_id) === String(card.member_id); });
  if (!member) {
    return { ok: false, level: 'ERROR', message: 'Member profile linked to this QR card was not found.' };
  }
  if (String(member.status) !== 'ACTIVE') {
    return { ok: false, level: 'ERROR', message: 'Member account is not active.' };
  }

  const displayName = member.full_name_si || member.full_name_en;
  const safeSource = ['QR', 'MANUAL', 'OFFLINE_SYNC'].indexOf(source) >= 0 ? source : 'QR';

  if (mode === 'SPECIAL_DUTY') {
    if (!dutyId) {
      return { ok: false, level: 'ERROR', message: 'Please select a Special Duty session first.' };
    }
    const duties = readGuildRows_('Duty_Roster', guildId);
    const duty = duties.find(function (d) { return String(d.duty_id) === dutyId; });
    if (!duty) {
      return { ok: false, level: 'ERROR', message: 'Selected duty was not found.' };
    }

    // Optional roster validation (if assigned list is populated)
    const assignedRaw = String(duty.assigned_member_ids || '').trim();
    if (assignedRaw) {
      const assignedIds = assignedRaw.split(',').map(function (x) { return x.trim(); }).filter(Boolean);
      if (assignedIds.length > 0 && assignedIds.indexOf(String(member.member_id)) === -1) {
        return {
          ok: false,
          level: 'ERROR',
          message: displayName + ' is not assigned to duty: ' + (duty.title_si || duty.title_en),
        };
      }
    }

    const dutyAttRows = readGuildRows_('Duty_Attendance', guildId);
    if (clientEventId && dutyAttRows.some(function (a) { return String(a.client_event_id) === clientEventId; })) {
      return { ok: true, level: 'WARNING', member_name: displayName, badge: 'SYNCED', message: 'Duplicate offline duty scan skipped.' };
    }

    const existing = dutyAttRows.find(function (a) {
      return String(a.duty_id) === dutyId && String(a.member_id) === String(member.member_id) && String(a.date_key) === dateKey;
    });

    if (!existing) {
      const rec = {
        duty_att_id: makeId_('DAT'),
        guild_id: guildId,
        duty_id: dutyId,
        duty_title: duty.title_si || duty.title_en,
        date_key: dateKey,
        member_id: member.member_id,
        admission_no: member.admission_no,
        member_name: displayName,
        check_in_time: timeText,
        check_in_ms: scanMs,
        check_out_time: '',
        check_out_ms: '',
        duration_minutes: 0,
        status: 'CHECKED_IN',
        source: safeSource,
        client_event_id: clientEventId,
        recorded_by: ctx.email,
        created_at: nowIso_(),
        updated_at: nowIso_(),
      };
      appendRow_('Duty_Attendance', rec);
      writeAuditLog_(guildId, ctx.email, ctx.role, 'DUTY_CHECK_IN', 'DUTY_ATTENDANCE', rec.duty_att_id, displayName + ' checked in for ' + rec.duty_title);
      return { ok: true, level: 'SUCCESS', member_name: displayName, badge: 'CHECKED_IN', message: 'Duty check-in recorded at ' + timeText };
    }

    if (String(existing.status) === 'CHECKED_IN') {
      const duration = Math.max(0, Math.round((scanMs - Number(existing.check_in_ms)) / 60000));
      updateRowByKey_('Duty_Attendance', 'duty_att_id', existing.duty_att_id, {
        check_out_time: timeText,
        check_out_ms: scanMs,
        duration_minutes: duration,
        status: 'COMPLETED',
        updated_at: nowIso_(),
      });
      writeAuditLog_(guildId, ctx.email, ctx.role, 'DUTY_CHECK_OUT', 'DUTY_ATTENDANCE', existing.duty_att_id, displayName + ' completed duty (' + duration + ' min)');
      return { ok: true, level: 'SUCCESS', member_name: displayName, badge: duration + 'm', message: 'Duty check-out recorded (' + duration + ' min).' };
    }

    return { ok: true, level: 'WARNING', member_name: displayName, badge: 'DONE', message: displayName + ' already completed this duty today.' };
  }

  // MORNING Attendance Mode
  const attRows = readGuildRows_('Attendance', guildId);
  if (clientEventId && attRows.some(function (a) { return String(a.client_event_id) === clientEventId; })) {
    return { ok: true, level: 'WARNING', member_name: displayName, badge: 'SYNCED', message: 'Duplicate offline scan skipped.' };
  }
  const dup = attRows.find(function (a) {
    return String(a.member_id) === String(member.member_id) && String(a.date_key) === dateKey;
  });
  if (dup) {
    return {
      ok: true,
      level: 'WARNING',
      member_name: displayName,
      badge: dup.status,
      message: 'Already marked ' + dup.status + ' today at ' + dup.check_in_time + '.',
    };
  }

  const cutoff = String(ctx.guild.morning_cutoff || getGuildSetting_(guildId, 'morning_cutoff', UNIGUILD_CONFIG.DEFAULT_CUTOFF));
  const cutoffParts = cutoff.split(':');
  const cutoffMinutes = (parseInt(cutoffParts[0], 10) || 7) * 60 + (parseInt(cutoffParts[1], 10) || 30);
  const hhmm = Utilities.formatDate(new Date(scanMs), UNIGUILD_CONFIG.TIMEZONE, 'HH:mm').split(':');
  const scanMinutes = parseInt(hhmm[0], 10) * 60 + parseInt(hhmm[1], 10);
  const status = scanMinutes <= cutoffMinutes ? 'PRESENT' : 'LATE';

  const rec = {
    attendance_id: makeId_('ATT'),
    guild_id: guildId,
    date_key: dateKey,
    member_id: member.member_id,
    admission_no: member.admission_no,
    member_name: displayName,
    grade: member.grade,
    class_name: member.class_name,
    house_name: member.house_name,
    check_in_time: timeText,
    check_in_ms: scanMs,
    status: status,
    source: safeSource,
    client_event_id: clientEventId,
    recorded_by: ctx.email,
    created_at: nowIso_(),
  };
  appendRow_('Attendance', rec);
  writeAuditLog_(guildId, ctx.email, ctx.role, 'ATTENDANCE_' + status, 'ATTENDANCE', rec.attendance_id, displayName + ' marked ' + status + ' at ' + timeText);
  return {
    ok: true,
    level: 'SUCCESS',
    member_name: displayName,
    badge: status,
    message: status + ' recorded at ' + timeText + ' (' + member.grade + (member.class_name ? '-' + member.class_name : '') + ')',
  };
}
