import ts from 'typescript';
import { readFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
const targets = JSON.parse(readFileSync('frontend/targets.json', 'utf8'));
const check = process.argv.includes('--check');
const options = {
  strict: true,
  target: ts.ScriptTarget.ES2022,
  module: ts.ModuleKind.None,
  types: [],
  skipLibCheck: true,
};
for (const [source, outputs] of Object.entries(targets)) {
  const program = ts.createProgram(
    [...(source === 'home.ts' ? ['frontend/session.ts'] : []), 'frontend/' + source],
    options,
  );
  const errors = ts.getPreEmitDiagnostics(program);
  if (errors.length) {
    console.error(
      ts.formatDiagnostics(errors, {
        getCanonicalFileName: (s) => s,
        getCurrentDirectory: () => process.cwd(),
        getNewLine: () => '\n',
      }),
    );
    process.exitCode = 1;
    continue;
  }
  program.emit(program.getSourceFile('frontend/' + source), (_, code) => {
    for (const file of outputs) {
      const text =
        '// Generated from frontend/' + source + ' by pnpm run build\n' + code.replaceAll('\r', '');
      if (check) {
        if (readFileSync(file, 'utf8').replaceAll('\r', '') !== text) {
          throw Error('请重新构建 ' + file);
        }
      } else {
        mkdirSync(dirname(file), { recursive: true });
        writeFileSync(file, text);
      }
    }
  });
}
