# language: pt
Funcionalidade: Agendamento de serviços
  Como cliente de um pequeno negócio
  Quero agendar um serviço num horário livre
  Para ser atendido sem conflito com outros clientes

  O "agora" dos testes é fixo em 2027-03-01T09:00 (America/Sao_Paulo).
  "Hoje", "amanhã" e "ontem" são calculados a partir desse mesmo Clock.

  Contexto:
    Dado que existe o serviço "Corte de cabelo" com duração de 60 minutos

  # C1 - sucesso (RN07)
  Cenário: Agendamento com sucesso
    Quando o cliente "Ana Souza" com contato "ana@email.com" solicita um agendamento amanhã às "10:00"
    Então o sistema deve confirmar o agendamento com status 201
    E o agendamento deve terminar amanhã às "11:00"
    E deve existir 1 agendamento ativo amanhã

  # C2 - falha e regra de negócio (RN04)
  Esquema do Cenário: Rejeitar horário que conflita com agendamento ativo
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando outro cliente solicita um agendamento amanhã às "<horario>"
    Então o sistema deve rejeitar a solicitação com status 409
    E deve informar o código "TIME_CONFLICT"
    E deve informar que o horário não está disponível
    E deve continuar existindo apenas 1 agendamento ativo amanhã

    Exemplos:
      | horario | caso                     |
      | 10:00   | sobreposição exata       |
      | 10:30   | começa durante o outro   |
      | 09:30   | termina durante o outro  |

  # C3 - sucesso e regra (decisão 3)
  Cenário: Aceitar horário encostado no fim de outro agendamento
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando outro cliente solicita um agendamento amanhã às "11:00"
    Então o sistema deve confirmar o agendamento com status 201
    E devem existir 2 agendamentos ativos amanhã

  # C5 - falha e regra de negócio (RN03)
  Esquema do Cenário: Rejeitar agendamento no passado
    Quando outro cliente solicita um agendamento <dia> às "<horario>"
    Então o sistema deve rejeitar a solicitação com status 400
    E deve informar o código "PAST_DATE"
    E nenhum agendamento deve ter sido gravado

    Exemplos:
      | dia   | horario |
      | ontem | 10:00   |
      | hoje  | 08:30   |

  # C6 - falha (RN01)
  Cenário: Rejeitar agendamento sem contato do cliente
    Quando um cliente sem contato solicita um agendamento amanhã às "10:00"
    Então o sistema deve rejeitar a solicitação com status 400
    E deve informar o código "VALIDATION_ERROR"
    E a mensagem deve ser "clientContact: é obrigatório"
    E nenhum agendamento deve ter sido gravado

  # C8 - falha e regra de negócio (RN02)
  Cenário: Rejeitar agendamento de serviço não cadastrado
    Quando um cliente solicita um agendamento amanhã às "10:00" para um serviço que não existe
    Então o sistema deve rejeitar a solicitação com status 404
    E deve informar o código "SERVICE_NOT_FOUND"
    E nenhum agendamento deve ter sido gravado

  # C9 - falha e regra de negócio (decisão 2: atendimento das 08:00 às 18:00)
  Esquema do Cenário: Rejeitar agendamento fora do horário de funcionamento
    Quando outro cliente solicita um agendamento amanhã às "<horario>"
    Então o sistema deve rejeitar a solicitação com status 400
    E deve informar o código "OUTSIDE_BUSINESS_HOURS"
    E nenhum agendamento deve ter sido gravado

    Exemplos:
      | horario | caso                                   |
      | 07:30   | começa antes da abertura               |
      | 17:30   | termina às 18:30, depois do fechamento |
