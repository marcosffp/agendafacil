# Evidências M5 - Fault Injection

Execução no Docker (`docker compose run --rm test test`, container `eclipse-temurin:21.0.13_9-jdk-noble`), branch `m5-fault-injection`; regeradas na branch `marcosffp/m6` (2026-12-07) depois da revisão do M5 (FI5 e correção do `finally` do FI4); regeradas de novo na branch `marcosffp/validacao` (2026-12-07) depois da revisão de 2026-12-07 (FI5 passou a provar que a falha chegou à disponibilidade e à criação). Regeneradas pela última vez na versão final (`v1.1`, 2026-12-07), a partir da suíte completa, depois do ajuste de isolamento do FI4. As versões anteriores estão no histórico do Git. Descrição dos cenários e fichas em [docs/fault-injection.md](../../docs/fault-injection.md).

## Prints

Prints em janela de terminal com as saídas reais registradas nesta pasta (o cabeçalho de cada print diz o arquivo de origem).

| Print | O que mostra |
| --- | --- |
| [prints/01-execucao-fault-injection.png](prints/01-execucao-fault-injection.png) | Execução da classe: avisos do tratador de erros, linhas `FI1 \|` a `FI5 \|` e `Tests run: 6, Failures: 0` |
| [prints/02-contraprova-sem-transactional.png](prints/02-contraprova-sem-transactional.png) | Contraprova 1: sem `@Transactional`, o FI1 falha (`PENDING` órfão) |
| [prints/03-contraprova-save-sem-flush.png](prints/03-contraprova-save-sem-flush.png) | Contraprova 2: `save` sem flush, o FI2 falha dentro da transação |
| [prints/04-contraprova-fi5-dado-em-memoria.png](prints/04-contraprova-fi5-dado-em-memoria.png) | Contraprova 3: criação que confia no dado corrompido, o FI5 falha |
| [prints/05-contraprova-fi5-sem-ponto-de-injecao.png](prints/05-contraprova-fi5-sem-ponto-de-injecao.png) | Contraprova 4: criação que pula o ponto de injeção, o FI5 atual falha (o anterior passava) |
| [prints/06-contraprova-isolamento-fi4.png](prints/06-contraprova-isolamento-fi4.png) | Contraprova 5: isolamento do FI4, com a mutação falham só FI1 a FI4 |

![Execução da classe de Fault Injection](prints/01-execucao-fault-injection.png)

## Saídas em texto

| Arquivo | Conteúdo |
| --- | --- |
| [m5-fault-injection.md](m5-fault-injection.md) | Por cenário: falha injetada, resposta, estado antes, dentro da transação e depois, recuperação; as 5 execuções seguidas da classe e as 3 execuções depois da revisão de 2026-12-07; a contraprova (regressões temporárias que os testes detectam, inclusive as duas do FI5) |
| [m5-falhas-terminal.log](m5-falhas-terminal.log) | Saída da classe `InjecaoDeFalhasTest`: linhas de resumo `FI1 \| ...` a `FI5 \| ...`, logs do tratador de erros e `Tests run: 6, Failures: 0` |
| [m5-testes.log](m5-testes.log) | Resumo da suíte completa: 174 testes passando |
| [contraprova-isolamento-fi4.log](contraprova-isolamento-fi4.log) | Saída da contraprova 5 (mutação numa cópia descartável; só `InjecaoDeFalhasTest`) |
