# 27. Integração de Telemetria e UX com Microsoft Clarity sob Opt-in Estrito

> **Status:** Aprovado  
> **Data:** 26/11/2026  
> **Autores:** LexiCage AI Core Team  
> **Decisores:** Constituição de Engenharia, Usuário  
> **Contexto:** Etapa 33 (E33) — Ciclo PDCA `v2.1.3`

---

## 1. Contexto e Motivação
A equipe de produto busca compreender padrões reais de uso, navegação, pontos de fricção e *dead clicks* nas telas do aplicativo para otimizar a experiência do usuário. O Microsoft Clarity oferece mapas de calor (heatmaps) e gravação de interações sem custo de licenciamento. No entanto, por se tratar de um aplicativo focado em estudo profundo de idiomas com recursos de caligrafia livre, geração de redações, chat de conversação com IA e configuração de chaves de API privadas (Gemini, Groq, Ollama), a privacidade dos dados do usuário é inegociável.

## 2. Decisão Arquitetural
Adota-se o SDK oficial `com.microsoft.clarity:clarity-compose:3.10.0` com as seguintes salvaguardas mandatórias:

1. **Opt-in Estrito (Default Off):**
   - A telemetria permanece desligada por padrão (`false`).
   - O usuário precisa habilitar explicitamente via switch em `AjustesScreen.kt` (aba Preferências).
   - O consentimento é armazenado localmente em `SharedPreferences`.

2. **Mascaramento Incondicional de PII e Segredos (`Modifier.clarityMask()`):**
   - Independentemente da configuração remota do painel Clarity, as telas que processam dados pessoais e textos livres do usuário recebem mascaramento client-side:
     - `WritingLabScreen.kt`: Área de desenho (`DrawingCanvas`), campo de rascunho de texto e card de análise.
     - `ConversaScreen.kt`: Lista de mensagens e campo de entrada de texto.
     - `AjustesScreen.kt`: Campos de chaves de API, senhas e configurações de host.

3. **Isolamento de Runtime (`ClarityAnalyticsManager`):**
   - Centralização de todo o ciclo de vida do SDK em `com.example.data.analytics.ClarityAnalyticsManager`.
   - Execução defensiva: todas as invocações de API externa do Clarity são protegidas por blocos `try-catch` para garantir que eventuais falhas do SDK da Microsoft nunca crasheiem o LexiCage AI.
   - Em ambiente de testes (Robolectric / JVM) ou quando nenhum Project ID válido estiver configurado, o gerenciador opera silenciosamente como no-op.

4. **Conformidade com Regras de Compilação R8/ProGuard:**
   - Adicionadas regras em `app/proguard-rules.pro` para preservar o pacote `com.microsoft.clarity.**` contra otimizações agressivas que pudessem quebrar a reconstrução de layout.

## 3. Consequências
- **Positivas:**
  - Capacidade de auditar e melhorar a usabilidade real das telas e componentes do Design System.
  - Total conformidade com LGPD/GDPR e princípios de privacidade por padrão (Privacy by Default).
  - Risco zero de vazamento de credenciais de IA ou conversas confidenciais para servidores de terceiros.
- **Negativas / Limitações:**
  - Heatmaps e gravações de sessão não exibirão o conteúdo textual das conversas ou dos cadernos de caligrafia (apenas contornos mascarados e padrões de clique/rolagem).
  - Dados só serão coletados de usuários que explicitamente optarem por colaborar com o diagnóstico de usabilidade.
