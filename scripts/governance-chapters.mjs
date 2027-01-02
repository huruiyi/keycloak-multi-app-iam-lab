import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import assert from 'node:assert/strict';

process.chdir(fileURLToPath(new URL('../', import.meta.url)));
const load = (path) => readFileSync(path, 'utf8').replaceAll('\r', '');
const base = 'chapters/08-enterprise-iam';
const catalog = JSON.parse(load('chapters/index.json'));
const chapters = catalog.filter((x) => x.number >= 9);
assert.deepEqual(
  chapters.map((c) => c.number),
  Array.from({ length: 10 }, (_, i) => i + 9),
);
for (const { number: n, dir } of chapters) {
  const id = String(n).padStart(2, '0');
  const ports = (text) => text.replace(/1880([0-3])/g, (_, i) => String(31000 + n * 10 + Number(i)));
  const compose = ports(load(base + '/compose.yml'))
    .replaceAll('ch08', 'ch' + id)
    .replaceAll('CH08', 'CH' + id)
    .replace('10.237.8.', '10.237.' + n + '.')
    .replace('context: .', 'context: ../08-enterprise-iam')
    .replaceAll('./infrastructure/', '../08-enterprise-iam/infrastructure/')
    .replace('../08-enterprise-iam/infrastructure/keycloak/realms:', './realms:')
    .replace(
      '  DEMO_KEYCLOAK_URL:',
      '  DEMO_STAGE: "' +
        n +
        '"\n' +
        (n >= 10 ? '  SPRING_FLYWAY_LOCATIONS: classpath:db/business,classpath:db/paged\n' : '') +
        '  DEMO_KEYCLOAK_URL:',
    )
    .replace(
      'SPRING_PROFILES_ACTIVE: center',
      'SPRING_PROFILES_ACTIVE: center,governance\n      SPRING_FLYWAY_LOCATIONS: classpath:db/center,classpath:db/governance',
    );
  const files = {
    'compose.yml': compose,
    'realms/demo-realm.json': ports(load(base + '/infrastructure/keycloak/realms/demo-realm.json')),
  };
  if (process.argv.includes('--write')) {
    mkdirSync('chapters/' + dir + '/realms', { recursive: true });
  }
  for (const [name, data] of Object.entries(files)) {
    const path = 'chapters/' + dir + '/' + name;
    if (process.argv.includes('--write')) {
      writeFileSync(path, data);
    } else {
      assert.equal(load(path), data, '章节配置漂移，请核对 ' + path);
    }
  }
}
console.log('CH09–18 Compose、Realm、端口和章节顺序检查通过');
