// Turns every event into one fixed log line, which alert.json watches. See README.md.
// Why nothing of the request is read: the event holds the text of a report, and its headers the uid of who reported.
import { createServer } from 'node:http';

const LINE = '{"signal":"shared-content-to-review"}';

const server = createServer((request, response) => {
  // Thrown away, never kept: an unread body would block the connection.
  request.resume();
  if (request.method !== 'POST') return response.writeHead(405, { allow: 'POST' }).end();
  // Before the answer, so that Eventarc repeats the event if the line could not be written.
  console.log(LINE);
  return response.writeHead(204).end();
});

server.listen(process.env.PORT);
// Cloud Run sends this before it ends an instance: requests which are being answered are finished.
process.on('SIGTERM', () => server.close());
