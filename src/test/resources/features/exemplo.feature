# language: pt
Funcionalidade: Exemplo de validação da pilha (Macro 1)
  Cenário de exemplo exigido pelo gatilho do plano B: prova que Cucumber 8,
  JUnit 6, Spring Boot 4 e RestTestClient funcionam juntos.

  Cenário: Consultar os serviços cadastrados
    Dado que existe o serviço "Corte de cabelo" com duração de 60 minutos
    Quando o cliente consulta a lista de serviços
    Então o sistema deve responder com status 200
    E a lista deve conter o serviço "Corte de cabelo" com duração de 60 minutos
