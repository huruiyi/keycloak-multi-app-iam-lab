import parser from '@typescript-eslint/parser';
export default [
  {
    files: ['**/*.ts', '**/*.mjs'],
    languageOptions: { parser },
    rules: {
      curly: ['error', 'all'],
      'no-restricted-syntax': [
        'error',
        { selector: "VAttribute[directive=true][key.name.name='html']", message: '使用安全的文本绑定' },
        {
          selector:
            "CallExpression[callee.property.name='setItem'] > Literal[value=/token|password|secret/i]",
          message: '禁止直接存储令牌、密码或密钥',
        },
      ],
      'no-debugger': 'error',
      'no-duplicate-imports': 'error',
      'no-unreachable': 'error',
      'no-dupe-keys': 'error',
      'no-empty': 'error',
      'no-unsafe-finally': 'error',
    },
  },
];
