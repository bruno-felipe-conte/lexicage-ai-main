# 00 — Índice Geral do Dossiê Técnico e de Produto: LexiCage AI

> **Escopo:** Engenharia reversa integral, documentação operacional e mapeamento arquitetural do projeto **LexiCage AI** (`com.aistudio.lexicage.cxhwfm`), baseado exclusivamente em evidências verificáveis no código-fonte, configurações, testes automatizados e artefatos do repositório.  
> **Estado base analisado:** Commit `9dedb83` (Tag `e6-fechada`) • APK `lexicage-ai-v1.4.4-debug.apk`.

---

## Como Navegar neste Dossiê

| Documento | Título | Conteúdo Principal | Público Recomendado |
| :--- | :--- | :--- | :--- |
| [**01_IDENTIDADE_E_CONCEPCAO.md**](01_IDENTIDADE_E_CONCEPCAO.md) | Identidade e Concepção do Produto | Propósito, problema, personas, diferenciais, proposta original vs. implementação real | Todos (Produto, Cliente, Engenharia) |
| [**02_INVENTARIO_DE_FUNCIONALIDADES.md**](02_INVENTARIO_DE_FUNCIONALIDADES.md) | Inventário Completo de Funcionalidades | Catálogo exaustivo por módulo com entradas, saídas, regras, erros e classificação | Produto, QA, Engenharia |
| [**03_INTERFACE_E_EXPERIENCIA.md**](03_INTERFACE_E_EXPERIENCIA.md) | Interface, Telas e Experiência do Usuário | Telas, rotas, modais, componentes reutilizáveis, 6 temas Liquid Glass, WCAG 48dp | Design, Frontend, Produto |
| [**04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md**](04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md) | Sistema de Chat e Inteligência Artificial | ContextPack, prompts, fallback multi-provedor, parser JSON, streaming, regra 3+2 | Engenharia de IA, Backend/Core |
| [**05_PLUGINS_E_INTEGRACOES.md**](05_PLUGINS_E_INTEGRACOES.md) | Plugins, Ferramentas e Integrações | 12 plugins nativos, EventBus, Anki/Notion, Obsidian SAF, Ollama, Gemini, MediaPipe, `server.py` | Arquitetura, Integrações |
| [**06_ARQUITETURA_TECNICA.md**](06_ARQUITETURA_TECNICA.md) | Arquitetura e Engenharia | Camadas, MVVM/StateFlow, C++/JNI (`llama.cpp` vs. MediaPipe), backend Python, build | Engenharia, Tech Lead |
| [**07_BANCO_DE_DADOS_E_MODELOS.md**](07_BANCO_DE_DADOS_E_MODELOS.md) | Banco de Dados e Modelos | Room (`LexiCageDatabase` v6 e `LemmaCacheDatabase` v2), SQLite `server.py`, DataStore/Prefs | Dados, Engenharia |
| [**08_SEGURANCA_E_INFRAESTRUTURA.md**](08_SEGURANCA_E_INFRAESTRUTURA.md) | Segurança e Infraestrutura | MASVS, `usesCleartextTraffic`, chaves/API keys, ProGuard/R8, CI/linter, testes | Segurança, DevOps, QA |
| [**09_DIAGRAMAS_E_FLUXOS.md**](09_DIAGRAMAS_E_FLUXOS.md) | Mapas de Funcionamento e Diagramas | 8 diagramas Mermaid obrigatórios fielmente baseados no código real | Todos (Onboarding Técnico) |
| [**10_DIAGNOSTICO_ATUAL.md**](10_DIAGNOSTICO_ATUAL.md) | Estado Atual e Diagnóstico do Projeto | Concluído vs. parcial vs. código morto (`GgufInferenceEngine`, `server.py` não chamado), dívidas | Tech Lead, Produto |
| [**11_MAPA_DE_DEPENDENCIAS_E_IMPACTOS.md**](11_MAPA_DE_DEPENDENCIAS_E_IMPACTOS.md) | Mapa de Dependências e Impactos | Matriz de impacto cruzada e pontos seguros de extensão | Engenharia, Planejamento |
| [**12_APRESENTACAO_DO_PRODUTO.md**](12_APRESENTACAO_DO_PRODUTO.md) | Documentação para Apresentação | Guia acessível para estagiários, novos colaboradores e clientes | Estagiários, Clientes, Stakeholders |
| [**13_GLOSSARIO_TECNICO.md**](13_GLOSSARIO_TECNICO.md) | Glossário Técnico | Definições precisas de termos de domínio (Gaiola Léxica, 3+2, Pareto 80/20, FSRS, etc.) | Todos |
| [**14_INDICE_DE_EVIDENCIAS.md**](14_INDICE_DE_EVIDENCIAS.md) | Índice de Evidências | Rastreabilidade direta de arquivos, classes, rotas e suítes de testes | Auditoria, Engenharia |

---

## Escala de Classificação Utilizada em Todo o Dossiê

- **IMPLEMENTADO E VALIDADO:** Existe implementação completa no código e há evidência direta de funcionamento (testes unitários, Robolectric/E2E ou inspeção verificada de build/execução).
- **IMPLEMENTADO, NÃO VALIDADO:** Existe implementação no código, porém sua execução real em dispositivo físico/serviço externo não foi comprovada neste ambiente.
- **PARCIALMENTE IMPLEMENTADO:** Existe apenas parte da funcionalidade ou fluxo incompleto/desconectado.
- **PLANEJADO:** Existe documentação, roadmap ou contrato indicando desenvolvimento futuro.
- **NÃO IMPLEMENTADO:** Não foi encontrada implementação nem evidência de execução.
- **DESCONTINUADO:** Funcionalidade comentada, substituída ou abandonada (ex.: Firebase AI).
- **INDETERMINADO:** Não existem evidências suficientes para concluir.
