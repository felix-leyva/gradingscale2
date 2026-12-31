// Wiring of the Cloud Run function `stopDatabase`; the only file that needs a package. See README.md.
import { cloudEvent } from '@google-cloud/functions-framework';
import { managementClient } from './management.mjs';
import { metadataToken } from './metadataToken.mjs';
import { onAlert } from './onAlert.mjs';

const client = managementClient({ token: () => metadataToken() });

cloudEvent('stopDatabase', (event) => onAlert(event, {
  instances: process.env.STOP_INSTANCES,
  client,
  now: Date.now,
  log: (entry) => console.log(JSON.stringify(entry)),
}));
