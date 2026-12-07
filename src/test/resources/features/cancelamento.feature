# language: pt
Funcionalidade: Cancelamento de agendamentos
  Como cliente
  Quero cancelar um agendamento ativo
  Para liberar o horário para outra pessoa

  Contexto:
    Dado que existe o serviço "Corte de cabelo" com duração de 60 minutos

  # C4 - sucesso e regra (RN06)
  Cenário: Cancelar agendamento e liberar o horário
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando o cliente cancela esse agendamento
    Então o sistema deve confirmar o cancelamento com status 200
    E o horário das "10:00" de amanhã deve aparecer na disponibilidade
    E outro cliente deve conseguir agendar amanhã às "10:00"

  # C7 - falha e regra de negócio (RN05: só se cancela o que ainda não foi cancelado)
  Cenário: Rejeitar cancelamento repetido
    Dado que existe um agendamento ativo amanhã às "10:00"
    E esse agendamento já foi cancelado
    E passaram-se 30 minutos desde o cancelamento
    Quando o cliente tenta cancelar esse agendamento novamente
    Então o sistema deve rejeitar a solicitação com status 409
    E deve informar o código "ALREADY_CANCELLED"
    E o agendamento deve continuar cancelado com a data do primeiro cancelamento

  # C10 - falha e regra de negócio (RN05: só se cancela agendamento existente)
  Cenário: Rejeitar cancelamento de agendamento inexistente
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando o cliente tenta cancelar um agendamento que não existe
    Então o sistema deve rejeitar a solicitação com status 404
    E deve informar o código "APPOINTMENT_NOT_FOUND"
    E o agendamento existente deve continuar ativo, sem cancelamento registrado
