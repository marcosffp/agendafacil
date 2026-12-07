# language: pt
Funcionalidade: Consulta de serviços (RF01)
  Como cliente
  Quero ver os serviços oferecidos, com a duração de cada um
  Para escolher o que agendar

  Cenário: Consultar os serviços cadastrados
    Dado que existe o serviço "Corte de cabelo" com duração de 60 minutos
    Quando o cliente consulta a lista de serviços
    Então o sistema deve responder com status 200
    E a lista deve conter o serviço "Corte de cabelo" com duração de 60 minutos
