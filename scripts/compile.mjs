import ts from 'typescript';
import { readFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
const targets = JSON.parse(readFileSync('frontend/targets.json', 'utf8'));
const check = process.argv.includes('--check');
for (const [source, outputs] of Object.entries(targets)) {
  const options = {
    strict: ['roles.ts', 'examples.ts'].includes(source),
    target: ts.ScriptTarget.ES2024,
    module: ts.ModuleKind.None,
    types: [],
    skipLibCheck: true,
  };
  const program = ts.createProgram(
    [...(['admin.ts', 'business.ts'].includes(source) ? ['frontend/ui.ts'] : []), 'frontend/' + source],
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
        if (readFileSync(file, 'utf8').replaceAll('\r', '') !== text) throw Error('请重新构建 ' + file);
      } else {
        mkdirSync(dirname(file), { recursive: true });
        writeFileSync(file, text);
      }
    }
  });
}
