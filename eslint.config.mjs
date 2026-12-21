import parser from '@typescript-eslint/parser'
export default [{files:['**/*.ts','**/*.mjs'],languageOptions:{parser},rules:{'no-debugger':'error','no-duplicate-imports':'error','no-unreachable':'error','no-dupe-keys':'error','no-empty':'error','no-unsafe-finally':'error'}}]
