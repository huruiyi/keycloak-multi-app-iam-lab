import { execFileSync } from 'node:child_process';
import { readFileSync, existsSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

process.chdir(fileURLToPath(new URL('../', import.meta.url)));
const paths = execFileSync(
  'git',
  ['-c', 'core.quotepath=false', 'ls-files', '--cached', '--others', '--exclude-standard', '-z'],
  { maxBuffer: 32 * 1024 * 1024 },
)
  .toString()
  .split('\0')
  .filter((f) => f && existsSync(f) && !/(^|\/)(target|node_modules|dist|\.idea)\//.test(f));
const errors = [];
let links = 0;
for (const file of paths) {
  if (!/(^|\/)(README\.md|pom\.xml)$|\/src\/main\/.*\.java$/.test(file)) {
    continue;
  }
  const text = readFileSync(file, 'utf8');
  const reject = (pattern, why) => {
    if (pattern.test(text)) {
      errors.push(file + ' ' + why);
    }
  };
  if (file.endsWith('pom.xml')) {
    reject(/<\/(?:groupId|artifactId)>[ \t]*<(?:artifactId|version)>/, '依赖坐标必须分行');
    reject(/org\.mapstruct|mapstruct-plus/, '请手动映射 DTO');
  } else if (file.endsWith('.java')) {
    reject(
      /\b(?:JdbcClient|JdbcTemplate)\b|@(?:Select|Insert|Update|Delete)\s*\(/,
      '持久化请使用 MyBatis-Plus 或 Mapper XML',
    );
    if (/@(?:Rest)?Controller\b/.test(text)) {
      reject(/\b\w+Mapper\s+\w+\s*[,;)]/, 'Controller 不应直接访问 Mapper');
    }
    if (/@Service\b/.test(text)) {
      reject(/@Scheduled\b/, '请将调度移到 Job');
    }
    if (/@Mapper\b/.test(text)) {
      reject(/@Transactional\b/, '事务边界应位于服务层');
    }
  } else {
    const markdown = text.replace(/^```[^\n]*\n[\s\S]*?^```/gm, '');
    for (const [, url] of markdown.matchAll(/\]\(([^\s)]+)\)/g)) {
      if (/^(?:[a-z]+:|#|\/)/i.test(url)) {
        continue;
      }
      links++;
      const target = decodeURIComponent(url.split(/[?#]/)[0]);
      if (!existsSync(resolve(dirname(file), target))) {
        errors.push(file + ' 链接失效 ' + url);
      }
    }
  }
}
if (errors.length) {
  throw Error(errors.join('\n'));
}
console.log('工程边界及 README 本地路径检查通过，链接数', links);
