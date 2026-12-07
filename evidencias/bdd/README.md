# Evidências M4 - BDD

Execução no Docker (`docker compose run --rm test test`, container `eclipse-temurin:21.0.13_9-jdk-noble`), branch `m4-bdd`; regeradas na branch `marcosffp/m6` (2026-12-07) depois da revisão do M4 (C8 e C9, linguagem do negócio no C1 e um único "Quando" no C4). Descrição dos cenários em [docs/bdd.md](../../docs/bdd.md).

| Arquivo | Conteúdo |
| --- | --- |
| [cucumber-report.html](cucumber-report.html) | Relatório HTML do Cucumber (cópia de `target/cucumber-report.html`): 2 funcionalidades, 9 cenários (13 execuções com os exemplos) e o cenário de exemplo do M1, todos aprovados |
| [m4-bdd-terminal.log](m4-bdd-terminal.log) | Saída do Cucumber na execução acima: cada passo com ✔ e o resumo `Tests run: 14, Failures: 0` |
| [m4-testes.log](m4-testes.log) | Resumo da suíte completa no Docker: 171 testes passando (152 do M3, 13 execuções dos cenários BDD e 6 testes de Fault Injection) |
