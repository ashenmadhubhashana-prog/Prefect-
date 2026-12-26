/**
 * UniGuild — Server-Side Google Login & RBAC Authorization
 * NEVER trusts email or role sent from the frontend.
 */

function getAuthenticatedEmail_() {
  const email = String(Session.getActiveUser().getEmail() || '').trim().toLowerCase();
  if (!email) {
    throw new Error(
      'AUTH_REQUIRED: Unable to verify Google account email. Open the Web App directly (outside restricted iframes) and sign in with Google.'
    );
  }
  return email;
}

function isSuperAdminEmail_(email) {
  if (!email) return false;
  if (email.toLowerCase() === UNIGUILD_CONFIG.SUPER_ADMIN_EMAIL.toLowerCase()) return true;
  const users = readRows_('Users');
  return users.some(function (u) {
    return String(u.email).toLowerCase() === email.toLowerCase() &&
      String(u.role) === UNIGUILD_CONFIG.ROLES.SUPER_ADMIN &&
      String(u.status) === 'ACTIVE';
  });
}

function getUserMemberships_(email) {
  const target = email.toLowerCase();
  const guilds = readRows_('Guilds');
  const guildMap = {};
  guilds.forEach(function (g) { guildMap[g.guild_id] = g; });

  const users = readRows_('Users');
  return users
    .filter(function (u) {
      return String(u.email).toLowerCase() === target &&
        String(u.guild_id) !== 'GLOBAL' &&
        String(u.status) === 'ACTIVE';
    })
    .map(function (u) {
      const g = guildMap[u.guild_id] || {};
      return {
        user_id: u.user_id,
        guild_id: u.guild_id,
        guild_name_si: g.name_si || '',
        guild_name_en: g.name_en || '',
        guild_status: g.status || '',
        role: u.role,
        member_id: u.member_id || '',
        language: u.language || 'SI',
      };
    });
}

function requireAuth_() {
  const email = getAuthenticatedEmail_();
  const superAdmin = isSuperAdminEmail_(email);
  return { email: email, isSuperAdmin: superAdmin };
}

function requireSuperAdmin_() {
  const auth = requireAuth_();
  if (!auth.isSuperAdmin) {
    throw new Error('FORBIDDEN: Super Admin permission required.');
  }
  return auth;
}

/**
 * Verifies user belongs to guildId with one of allowedRoles (or is Super Admin).
 */
function requireGuildRole_(guildId, allowedRoles) {
  const auth = requireAuth_();
  const gid = String(guildId || '').trim();
  if (!gid) throw new Error('guild_id is required.');

  const guilds = readRows_('Guilds');
  const guild = guilds.find(function (g) { return String(g.guild_id) === gid; });
  if (!guild) throw new Error('NOT_FOUND: School guild not found.');

  if (auth.isSuperAdmin) {
    return {
      email: auth.email,
      isSuperAdmin: true,
      role: UNIGUILD_CONFIG.ROLES.SUPER_ADMIN,
      guild: guild,
    };
  }

  // Guild creator is always treated as SCHOOL_ADMIN of their own guild
  const isOwner = String(guild.admin_email).toLowerCase() === auth.email;
  const memberships = readGuildRows_('Users', gid);
  const membership = memberships.find(function (u) {
    return String(u.email).toLowerCase() === auth.email && String(u.status) === 'ACTIVE';
  });

  const effectiveRole = isOwner
    ? UNIGUILD_CONFIG.ROLES.SCHOOL_ADMIN
    : (membership ? String(membership.role) : '');

  if (!effectiveRole) {
    throw new Error('FORBIDDEN: You are not an active member of this school guild.');
  }

  if (Array.isArray(allowedRoles) && allowedRoles.length > 0 && allowedRoles.indexOf(effectiveRole) === -1) {
    throw new Error('FORBIDDEN: Your role (' + effectiveRole + ') cannot perform this action.');
  }

  return {
    email: auth.email,
    isSuperAdmin: false,
    role: effectiveRole,
    guild: guild,
    memberId: membership ? String(membership.member_id || '') : '',
  };
}

function adminRoles_() {
  return [UNIGUILD_CONFIG.ROLES.SCHOOL_ADMIN, UNIGUILD_CONFIG.ROLES.TEACHER];
}

function officerRoles_() {
  return [
    UNIGUILD_CONFIG.ROLES.SCHOOL_ADMIN,
    UNIGUILD_CONFIG.ROLES.TEACHER,
    UNIGUILD_CONFIG.ROLES.HEAD_PREFECT,
    UNIGUILD_CONFIG.ROLES.DEPUTY_HEAD_PREFECT,
  ];
}

function allGuildRoles_() {
  return officerRoles_().concat([UNIGUILD_CONFIG.ROLES.PREFECT]);
}

function checkRateLimit_(bucketKey, maxRequests, windowSeconds) {
  const cache = CacheService.getScriptCache();
  const key = 'rl_' + String(bucketKey).replace(/[^a-zA-Z0-9_]/g, '').slice(0, 64);
  const cur = parseInt(cache.get(key) || '0', 10);
  if (cur >= maxRequests) {
    throw new Error('RATE_LIMIT: Too many requests. Please wait a moment.');
  }
  cache.put(key, String(cur + 1), windowSeconds || 60);
}
