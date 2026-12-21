import eslint from "@eslint/js";
import tseslint from "typescript-eslint";

// ESLint da UI (Fase 11 / task 13): rede de segurança ALÉM do `tsc` estrito
// (ui/tsconfig.json strict + noUnusedLocals/noUnusedParameters). Flat config do
// eslint 9 com typescript-eslint recommended (regra não type-checked — barata e
// estável; as regras type-checked exigem projectService e pesam no CI).
export default tseslint.config(
  { ignores: ["dist/**", "node_modules/**"] },
  eslint.configs.recommended,
  ...tseslint.configs.recommended
);
