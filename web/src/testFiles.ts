// Files from the repository that tests read as they are.

import { readFileSync } from 'node:fs';
import { join } from 'node:path';

/** The real applets/disk-doctor.json the desktop demos run, comments and all. */
export const diskDoctorText = readFileSync(join(__dirname, '..', '..', 'applets', 'disk-doctor.json'), 'utf8');
