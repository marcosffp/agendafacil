# language: pt
Funcionalidade: Cancelamento de agendamentos
  Como cliente
  Quero cancelar um agendamento ativo
  Para liberar o horário para outra pessoa

  Contexto:
    Dado que existe o serviço "Corte de cabelo" com duração de 60 minutos

  # C4 - sucesso e regra (RN06)
  Cenário: Cancelar libera o horário
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando o cliente cancela esse agendamento
    Então o sistema deve confirmar o cancelamento com status 200
    E o horário das "10:00" de amanhã deve aparecer na disponibilidade
    Quando outro cliente solicita um agendamento amanhã às "10:00"
    Então o sistema deve confirmar o agendamento com status 201
    E devem existir 1 agendamentos ativos amanhã

  # C7 - falha e regra de negócio (RN05)
  Cenário: Rejeitar cancelamento repetido
    Dado que existe um agendamento ativo amanhã às "10:00"
    E esse agendamento já foi cancelado
    Quando o cliente cancela esse agendamento
    Então o sistema deve rejeitar a solicitação com status 409
    E deve informar o código "ALREADY_CANCELLED"
    E o agendamento deve continuar cancelado com a mesma data de cancelamento
