# Evidências M5 - Fault Injection

Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`), branch `m5-fault-injection`; regeneradas na branch `marcosffp/m6` (2026-12-07) depois da revisão do M5 (FI5 e correção do `finally` do FI4); regeneradas de novo na branch `marcosffp/validacao` (2026-12-07) depois da revisão de 2026-12-07 (FI5 passou a provar que a falha chegou à disponibilidade e à criação). Na `v1.1` entrou o ajuste de isolamento do FI4. **Regeneradas pela última vez em 2026-12-07 (branch `marcosffp/correcao`, `v1.2`)**: o log e o print 01 vêm de `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest`; o `m5-testes.log`, de `docker compose run --rm test` (suíte completa). O cabeçalho de cada log diz o comando. As versões anteriores estão no histórico do Git. Descrição dos cenários e fichas em [docs/fault-injection.md](../../docs/fault-injection.md).

## Prints

Os prints **não são capturas de tela**: são as saídas reais registradas nesta pasta, mostradas numa janela no estilo de terminal pelo script [`evidencias/gerar-prints.mjs`](../gerar-prints.mjs), que só lê os arquivos (o cabeçalho de cada print diz o arquivo de origem). Os prints 02 a 05 vêm dos logs em [contraprovas/](contraprovas/) (linhas do `diff`, do comando, do tratador de erros, do resultado e da asserção que falhou).

| Print | O que mostra |
| --- | --- |
| [prints/01-execucao-fault-injection.png](prints/01-execucao-fault-injection.png) | Execução da classe (`-Dtest=InjecaoDeFalhasTest`): avisos do tratador de erros, linhas `FI1 \|` a `FI5 \|` e `Tests run: 6, Failures: 0` |
| [prints/02-contraprova-sem-transactional.png](prints/02-contraprova-sem-transactional.png) | Contraprova 1: sem `@Transactional`, o FI1 falha (`PENDING` órfão) |
| [prints/03-contraprova-save-sem-flush.png](prints/03-contraprova-save-sem-flush.png) | Contraprova 2: `save` sem flush, o FI2 falha dentro da transação |
| [prints/04-contraprova-fi5-dado-em-memoria.png](prints/04-contraprova-fi5-dado-em-memoria.png) | Contraprova 3: criação que confia no dado corrompido, o FI5 falha |
| [prints/05-contraprova-fi5-sem-ponto-de-injecao.png](prints/05-contraprova-fi5-sem-ponto-de-injecao.png) | Contraprova 4: criação que pula o ponto de injeção, o FI5 atual falha (o anterior passava) |
| [prints/06-contraprova-isolamento-fi4.png](prints/06-contraprova-isolamento-fi4.png) | Contraprova 5: isolamento do FI4; com o tratador respondendo 500, falham 5 testes antes da correção e só FI1 a FI4 depois |

![Execução da classe de Fault Injection](prints/01-execucao-fault-injection.png)

## Saídas em texto

| Arquivo | Conteúdo |
| --- | --- |
| [m5-fault-injection.md](m5-fault-injection.md) | Por cenário: falha injetada, resposta, estado antes, dentro da transação e depois, recuperação; as 5 execuções seguidas da classe e as 3 execuções depois da revisão de 2026-12-07; a contraprova (regressões temporárias que os testes detectam, inclusive as duas do FI5), com trechos copiados dos logs em `contraprovas/` |
| [m5-falhas-terminal.log](m5-falhas-terminal.log) | Saída da classe `InjecaoDeFalhasTest`: linhas de resumo `FI1 \| ...` a `FI5 \| ...`, logs do tratador de erros, `Tests run: 6, Failures: 0` e o tempo de cada teste (Surefire) |
| [m5-testes.log](m5-testes.log) | Resumo da suíte completa na `v1.2.1`: 186 testes passando |
| [contraprovas/](contraprovas/) | Um log por execução das contraprovas 1 a 4 (6 arquivos; a 3 e a 4 também contra o FI5 anterior à revisão): `diff` da alteração temporária e saída do Maven sem cortes a partir de `T E S T S` |
| [contraprova-isolamento-fi4.log](contraprova-isolamento-fi4.log) | Saídas da contraprova 5, antes e depois da correção do isolamento do FI4 (alteração numa cópia descartável; só `InjecaoDeFalhasTest`) |
