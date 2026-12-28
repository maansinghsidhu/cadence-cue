# Política de Privacidade — CadenceCue

**Data de Vigência:** 27 de dezembro de 2026  
**Desenvolvedor:** Northfield Software LTD (Maani Singh)  
**Endereço:** 89 Queens Head Road, Birmingham, Reino Unido  
**E-mail de Suporte:** maanindersinghsidhu@gmail.com  
**Link Web:** https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#cadence-cue

## 1. Arquitetura Offline-First e Criptografia/Isolamento de Contas
O CadenceCue executa seu medidor de cadência WPM ao vivo, seu detector de atividade vocal acústico de núcleo silábico, seu calculador de proporção de pausa e sua detecção de vícios de linguagem **100% localmente no seu dispositivo**. Você nunca é obrigado a criar uma conta, fazer login ou enviar áudio de microfone para usar os recursos principais de ensaio.

## 2. Áudio do Microfone (`RECORD_AUDIO`)
O áudio do microfone capturado durante o Ensaio com Microfone ao Vivo é processado em buffers de memória em tempo real no dispositivo para calcular envelopes de energia acústica, núcleos silábicos e variação de cadência. Gravações de áudio brutas **não** são enviadas para os servidores da Northfield Software LTD. Quando o reconhecimento de fala no dispositivo está ativo, a transcrição é gerenciada pelo serviço `SpeechRecognizer` do Android.

## 3. Recursos Pro Opcionais (Crítica de IA e Sincronización Cloud)
- **Firebase AI Logic (`gemini-2.5-flash`)**: Somente quando você toca explicitamente em **Analizar Entrega com IA** no CadenceCue Pro, a transcrição do seu ensaio e a telemetria de cadência anonimizada (WPM, contagem de pausas, marcas de tempo) são enviadas para o Firebase AI Logic para gerar feedback de ritmo.
- **Google Sign-In e Sincronização Cloud Opcionais**: Somente se você optar por fazer login com o Google nas Configurações do Estúdio, seus roteiros de cartões, resumos de ensaio e listas de observação personalizadas serão sincronizados no seu caminho de usuário privado dentro do banco de dados Cloud Firestore nomeado `cadence-cue`.

## 4. Google Play Billing
Assinaturas e desbloqueios vitalícios são processados com segurança pelo Google Play Billing. A Northfield Software LTD não coleta nem armazena detalhes de cartões de pagamento.

## 5. Exclusão de Dados e Contato
Você pode excluir cartões de roteiro e tomadas de ensaio locais diretamente no aplicativo, ou solicitar a exclusão completa dos dados da conta na nuvem a qualquer momento enviando um e-mail para `maanindersinghsidhu@gmail.com`.
