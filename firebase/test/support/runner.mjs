// Runs one case and says what did not behave as the rules promise. Shared with the real-server check.

/** A refused attempt: expected status, and `intact` false when something was written anyway. */
export function refusal(fault, response, { expected = 401, intact = true } = {}) {
  return { fault, expected, status: response.status, body: response.body, intact };
}

/** An accepted attempt; `holds` false when the server's state is not what it should be afterwards. */
export function acceptance(what, response, { expected = 200, holds = true } = {}) {
  return { what, expected, status: response.status, body: response.body, holds };
}

export async function runCase(testCase, client) {
  const context = testCase.arrange ? await testCase.arrange(client) : {};
  const refused = await testCase.refused(client, context);
  const control = await testCase.control(client, context);
  return { context, refused, control };
}

export function problemsOf({ refused, control }) {
  if (refused.length === 0 || control.length === 0) return ['a case needs a refusal and a control'];
  return [
    ...refused
      .filter((r) => r.status !== r.expected || !r.intact)
      .map((r) => `${r.fault}: expected ${r.expected}, got ${r.status}${r.intact ? '' : ', and data changed'}`),
    ...control
      .filter((c) => c.status !== c.expected || !c.holds)
      .map((c) => `control ${c.what}: expected ${c.expected}, got ${c.status} ${JSON.stringify(c.body)?.slice(0, 200)}${c.holds ? '' : ', state wrong'}`),
  ];
}
