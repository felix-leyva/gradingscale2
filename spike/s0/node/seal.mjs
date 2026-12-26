// Once the cleanup starts, the run must not deploy, write or create anything beside it: a signal does not
// stop the code that is awaiting a call.
export function seal() {
  let closed = false;
  const running = new Set();
  const refuse = () => {
    if (closed) throw new Error('The run is closing');
  };

  /** Wraps work that changes something; `close` waits for what is under way. */
  const changing = (work) => async (...args) => {
    refuse();
    const call = work(...args);
    running.add(call);
    try {
      return await call;
    } finally {
      running.delete(call);
    }
  };

  return {
    changing,
    /** The run's view of the database; the cleanup keeps the unwrapped one. */
    database: (database) => ({
      ...database,
      deploy: changing(database.deploy),
      set: changing(database.set),
      rest: (...args) => {
        refuse();
        return database.rest(...args);
      },
    }),
    async close() {
      closed = true;
      await Promise.allSettled([...running]);
    },
  };
}
