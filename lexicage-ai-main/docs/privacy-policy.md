# Política de Privacidade — LexiCage AI

> **Rascunho para publicação** (relatório de análise 2026-12-12, item S2). Hospede este texto em uma URL pública
> (GitHub Pages, site próprio) e troque `PrivacyNotice.PRIVACY_POLICY_URL` em
> `app/src/main/java/com/example/data/privacy/PrivacyNotice.kt` antes de enviar o app à Play Store.
> Revise com apoio jurídico; este rascunho descreve fielmente o que o código faz, mas não substitui parecer legal.

**Última atualização:** 12/12/2026 · **Controlador:** [nome/razão social do responsável] · **Contato:** [e-mail]

## 1. Resumo

O LexiCage AI é um tutor de idiomas *local-first*: seus textos, vocabulário, progresso de revisão e conversas ficam
armazenados **apenas no seu aparelho** (banco de dados Room). O app **não possui servidor próprio de contas** e não
exige cadastro. Dados só saem do aparelho quando **você** escolhe um recurso que depende de um serviço externo,
listado abaixo, e sempre usando as **suas próprias credenciais** (modelo BYOK — *bring your own key*).

## 2. Quais dados são tratados e onde

| Dado | Onde fica | Sai do aparelho? |
|---|---|---|
| Textos e PDFs importados, lemas extraídos, progresso FSRS | Banco local (Room), não incluído no backup automático do Android | Trechos do documento ativo e a lista de palavras em estudo são enviados ao provedor de IA **que você configurou**, a cada mensagem do chat |
| Conversas com o tutor, correções do seu texto | Banco local | Enviados ao provedor de IA configurado (histórico recente + resumo) |
| Imagem do traçado (Laboratório de Escrita) | Memória, descartada após o OCR | OCR offline (ML Kit Digital Ink) por padrão; **OCR em nuvem (Gemini) só se você escolher** |
| Áudio do microfone (ditado) | Não gravado pelo app | Processado pelo serviço de reconhecimento de fala do Android do seu aparelho |
| Chaves de API, token Hugging Face, webhook Notion, token Google | Cifrados com AES-256-GCM no Android Keystore | Enviados apenas ao respectivo provedor, em HTTPS |
| Diagnóstico local (erros, métricas) | Arquivo local, com chaves/tokens redigidos | Não. Você pode copiar o relatório manualmente |
| Reportar respostas | Banco local (motivo e data na mensagem) | Não. Fica apenas no aparelho; só é copiado para a área de transferência se você marcar a opção |
| Diagnóstico de usabilidade (Microsoft Clarity) | — | **Somente se você ativar** em Ajustes › Dados; desligado por padrão; conteúdo de chat e chaves mascarados |

## 3. Terceiros que podem receber dados (apenas quando você usa o recurso)

- **Provedores de IA em nuvem** escolhidos por você: Google Gemini, OpenRouter, Groq, OpenCode ou qualquer API
  compatível com OpenAI cujo endereço você informar. Políticas: as de cada provedor.
- **Ollama / servidor próprio**: só se você configurar um endereço; o app exige HTTPS fora do seu computador local.
- **Hugging Face / GitHub**: download de modelos de IA e vozes (nenhum dado pessoal é enviado além do pedido HTTP).
- **Serviço de voz (TTS) online**: o texto a ser lido em voz alta é enviado ao serviço configurado; a voz offline
  (Piper/sistema) não envia nada.
- **Conectores** (Notion, Google Docs, Obsidian via arquivo local, Anki via arquivo): só quando você aciona a
  sincronização/exportação; recebem o vocabulário/notas que você escolheu exportar.
- **Microsoft Clarity**: apenas com o seu opt-in explícito.

O app **não exibe anúncios**, **não vende dados** e **não usa SDKs de rastreamento publicitário**.

## 4. Base legal (LGPD)

Execução do serviço solicitado por você (art. 7º, V) e consentimento específico para recursos opcionais (Clarity,
OCR em nuvem, conectores). Dados de voz (áudio) não são armazenados pelo app.

## 5. Seus direitos (LGPD art. 18)

- **Acesso e portabilidade**: Ajustes › Dados › Exportar (JSON, CSV, Anki) e Backup (opcionalmente cifrado por senha).
- **Eliminação**: Ajustes › Dados › Apagar dados › "Apagar todos os dados" remove documentos, vocabulário, conversas,
  caches, chaves de API, tokens de conectores, registro de diagnóstico e cache de áudio. Desinstalar o app também
  remove tudo (o backup automático do Android está desativado).
- **Revogar consentimentos**: desative o Clarity ou troque para o provedor "Nativo Offline" a qualquer momento.
- Para dados já enviados a um provedor de IA, exerça seus direitos diretamente junto a ele.

## 6. Retenção

Os dados permanecem no aparelho até você apagá-los ou desinstalar o app. O cache de áudio TTS é limitado a 50 MB
com descarte automático. O registro de diagnóstico local mantém apenas os eventos mais recentes.

## 7. Segurança

Tráfego em texto claro é bloqueado (`usesCleartextTraffic=false`); credenciais cifradas no Android Keystore;
backups locais podem ser protegidos por senha (AES-256-GCM + PBKDF2); nenhum segredo é embutido no aplicativo.

## 8. Crianças

O app não é direcionado a menores de 13 anos e não coleta deliberadamente dados de crianças.

## 9. Alterações

Mudanças nesta política serão publicadas nesta URL com nova data de atualização.
