import ts from 'typescript';
import { readFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
const targets = JSON.parse(readFileSync('frontend/targets.json', 'utf8'));
const check = process.argv.includes('--check');
for (const [source, outputs] of Object.entries(targets)) {
  const options = {
    noImplicitReturns: true,
    strict: ['roles.ts', 'examples.ts', 'ui.ts'].includes(source),
    target: ts.ScriptTarget.ES2024,
    module: ts.ModuleKind.None,
    types: [],
    skipLibCheck: true,
  };
  const sources =
    source === 'admin.ts' ? ['frontend/members.ts', 'frontend/admin.ts'] : ['frontend/' + source];
  const program = ts.createProgram(
    [...(['admin.ts', 'business.ts'].includes(source) ? ['frontend/ui.ts'] : []), ...sources],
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
  let code = '';
  for (const file of sources) {
    program.emit(program.getSourceFile(file), (_, part) => {
      code += part;
    });
  }
  {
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
  }
}
