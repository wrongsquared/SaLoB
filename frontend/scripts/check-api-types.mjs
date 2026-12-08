/**
 * Regenerate Zod schemas from contracts into a temp dir and fail if they differ
 * from the committed src/shared/api/generated output.
 */
import { spawnSync } from 'node:child_process';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const generatedDir = 'src/shared/api/generated';
const tempDir = await mkdtemp(join(tmpdir(), 'salob-api-types-'));
const localBin = join(process.cwd(), 'node_modules', '.bin');
let exitCode = 0;

try {
  const generate = spawnSync(join(localBin, 'openapi-ts'), [], {
    env: {
      ...process.env,
      API_TYPES_OUT: tempDir,
      PATH: `${localBin}:${process.env.PATH ?? ''}`,
    },
    stdio: 'inherit',
  });

  if (generate.status !== 0) {
    exitCode = generate.status ?? 1;
  } else {
    const diff = spawnSync('diff', ['-ru', generatedDir, tempDir], {
      stdio: 'inherit',
    });

    if (diff.status !== 0) {
      console.error('\nGenerated API Zod schemas are stale. Regenerate and commit them:');
      console.error('  cd frontend && npm run api:generate');
      exitCode = 1;
    }
  }
} finally {
  await rm(tempDir, { recursive: true, force: true });
}

process.exit(exitCode);
