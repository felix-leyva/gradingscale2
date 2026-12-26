// The current ID token of each test user; refreshed before it runs out, except the copy kept as T0.
export function sessions(auth) {
  const users = new Map();
  return {
    set: (role, user) => users.set(role, user),
    get: (role) => {
      const user = users.get(role);
      if (!user) throw new Error(`No user ${role}`);
      return user;
    },
    roles: () => [...users.keys()],
    /** Call before a phase: a token with less than ten minutes left is replaced. */
    async freshen(role, margin = 10 * 60_000) {
      const user = users.get(role);
      if (user.expiresAt - Date.now() < margin) users.set(role, await auth.refresh(user.refreshToken));
      return users.get(role);
    },
    async renew(role) {
      users.set(role, await auth.refresh(users.get(role).refreshToken));
      return users.get(role);
    },
  };
}
