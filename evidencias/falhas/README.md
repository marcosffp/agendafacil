# Evidências M5 - Fault Injection

Execução no Docker (`docker compose run --rm test test`, container `eclipse-temurin:21.0.13_9-jdk-noble`), branch `m5-fault-injection`; regeradas na branch `marcosffp/m6` (2026-12-07) depois da revisão do M5 (FI5 e correção do `finally` do FI4). Descrição dos cenários e fichas em [docs/fault-injection.md](../../docs/fault-injection.md).

| Arquivo | Conteúdo |
| --- | --- |
| [m5-fault-injection.md](m5-fault-injection.md) | Por cenário: falha injetada, resposta, estado antes, dentro da transação e depois, recuperação; as 5 execuções seguidas da classe; a contraprova (regressões temporárias que os testes detectam) |
| [m5-falhas-terminal.log](m5-falhas-terminal.log) | Saída da classe `InjecaoDeFalhasTest`: linhas de resumo `FI1 \| ...` a `FI5 \| ...`, logs do tratador de erros e `Tests run: 6, Failures: 0` |
| [m5-testes.log](m5-testes.log) | Resumo da suíte completa: 171 testes passando |
