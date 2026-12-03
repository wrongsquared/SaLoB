import { defineConfig } from '@hey-api/openapi-ts';

const outputRoot = process.env.API_TYPES_OUT ?? 'src/shared/api/generated';
const postProcess = [
  {
    name: 'Prettier',
    command: 'prettier',
    args: ['--ignore-unknown', '{{path}}', '--write', '--config', './.prettierrc.json'],
  },
];

export default defineConfig([
  {
    input: '../contracts/user-service/openapi.json',
    output: { path: `${outputRoot}/user-service`, postProcess },
    plugins: ['zod'],
  },
  {
    input: '../contracts/food-service/openapi.json',
    output: { path: `${outputRoot}/food-service`, postProcess },
    plugins: ['zod'],
  },
  {
    input: '../contracts/ai-service/openapi.json',
    output: { path: `${outputRoot}/ai-service`, postProcess },
    plugins: ['zod'],
  },
]);
