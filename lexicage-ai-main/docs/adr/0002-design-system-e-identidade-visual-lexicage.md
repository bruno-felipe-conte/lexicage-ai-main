# ADR-0002: Arquitetura do Design System e Preservação de Temas Dinâmicos

- **Status:** Proposto (aguardando escolha da direção visual pelo usuário no `/plan`)
- **Data:** 2026-11-12

## Contexto
O aplicativo LexiCage AI já possui `ThemeConfig` baseado em JSON (permitindo temas dinâmicos como *Vanilla Reader*, *Apple Pure Light* e *Espresso Dark*) e três fontes embarcadas (`Lora`, `Plus Jakarta Sans`, `JetBrains Mono`), porém:
- `Type.kt` não expõe a escala tipográfica real do app, levando as telas a instanciar `FontFamily` repetidamente.
- Faltam tokens estruturados de elevação, raios de borda, espaçamento e camadas tonais.
- Algumas telas exibem quebras de layout em `360dp–412dp` e uso repetitivo de bordas `1.dp` planas.

## Opções Consideradas
1. **Substituir `ThemeConfig` por cores fixas em Compose (`Color.kt`)**: quebraria a seleção dinâmica de temas em Ajustes e a importação de temas JSON.
2. **Estender o sistema atual com `LexiDesignTokens` + `LexiFonts` derivados de `ThemeConfig`**: mantém 100% da compatibilidade com temas JSON dinâmicos, adiciona camadas tonais, elevação sutil, tipografia centralizada e componentes canônicos reutilizáveis.

## Decisão
Adotar a **Opção 2**, centralizando tokens em `ui/theme/LexiDesignTokens.kt` e `ui/theme/Type.kt`, fornecidos via `CompositionLocalProvider` em `Theme.kt`, e construindo componentes reutilizáveis em `ui/components/` sem alterar a lógica de negócio dos ViewModels ou repositórios.

## Consequências
- **Positivas:** Evolução visual profunda e consistente em todas as abas e 11 plugins; zero recomposições desnecessárias de fontes; temas dinâmicos preservados e elevados.
- **Negativas:** Requer passagem gradual pelas telas existentes para substituir cards/botões ad-hoc pelos componentes canônicos do Design System.
