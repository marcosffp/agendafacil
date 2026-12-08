package com.agendafacil.web;

/** Exemplos de corpo usados nas anotações do Swagger (mesmos valores de docs/contrato.md). */
final class ExemplosOpenApi {

    static final String SERVICOS = """
            [
              {"id": 1, "name": "Corte de cabelo", "description": "Corte masculino ou feminino", "price": 50.00, "durationMinutes": 60},
              {"id": 2, "name": "Barba", "description": "Barba com toalha quente", "price": 30.00, "durationMinutes": 30}
            ]""";

    static final String AGENDAMENTO = """
            {"id": 1, "clientName": "Ana Souza", "clientContact": "ana@email.com", "serviceId": 1,
             "startAt": "2027-03-10T10:00", "endAt": "2027-03-10T11:00", "status": "CONFIRMED",
             "createdAt": "2027-03-01T09:00", "cancelledAt": null}""";

    static final String AGENDAMENTOS = """
            [
              {"id": 1, "clientName": "Ana Souza", "clientContact": "ana@email.com", "serviceId": 1,
               "startAt": "2027-03-10T10:00", "endAt": "2027-03-10T11:00", "status": "CONFIRMED",
               "createdAt": "2027-03-01T09:00", "cancelledAt": null},
              {"id": 2, "clientName": "Bruno Lima", "clientContact": "(31) 99999-0000", "serviceId": 2,
               "startAt": "2027-03-10T14:00", "endAt": "2027-03-10T14:30", "status": "CANCELLED",
               "createdAt": "2027-03-01T09:05", "cancelledAt": "2027-03-02T08:00"}
            ]""";

    static final String DISPONIBILIDADE = """
            {"serviceId": 1, "date": "2027-03-10", "durationMinutes": 60,
             "slots": [
               {"startAt": "2027-03-10T08:00", "endAt": "2027-03-10T09:00"},
               {"startAt": "2027-03-10T11:00", "endAt": "2027-03-10T12:00"}
             ]}""";

    static final String ERRO_VALIDACAO = """
            {"code": "VALIDATION_ERROR", "message": "Parâmetro obrigatório ausente: date"}""";
    static final String ERRO_ID_INVALIDO = """
            {"code": "VALIDATION_ERROR", "message": "Valor inválido para 'id': abc"}""";
    static final String ERRO_DATA_PASSADA = """
            {"code": "PAST_DATE", "message": "Data no passado: 2027-02-28"}""";
    static final String ERRO_SERVICO = """
            {"code": "SERVICE_NOT_FOUND", "message": "Serviço 99 não encontrado"}""";
    static final String ERRO_AGENDAMENTO = """
            {"code": "APPOINTMENT_NOT_FOUND", "message": "Agendamento 99 não encontrado"}""";
    static final String CORPO_CRIACAO = """
            {"clientName": "Ana Souza", "clientContact": "ana@email.com", "serviceId": 1, "startAt": "2027-03-10T10:00"}""";
    static final String AGENDAMENTO_CANCELADO = """
            {"id": 1, "clientName": "Ana Souza", "clientContact": "ana@email.com", "serviceId": 1,
             "startAt": "2027-03-10T10:00", "endAt": "2027-03-10T11:00", "status": "CANCELLED",
             "createdAt": "2027-03-01T09:00", "cancelledAt": "2027-03-02T08:00"}""";
    static final String ERRO_CAMPO_OBRIGATORIO = """
            {"code": "VALIDATION_ERROR", "message": "clientContact: é obrigatório"}""";
    static final String ERRO_HORARIO_PASSADO = """
            {"code": "PAST_DATE", "message": "Horário no passado: 2020-01-01T10:00"}""";
    static final String ERRO_FORA_DO_HORARIO = """
            {"code": "OUTSIDE_BUSINESS_HOURS", "message": "Fora do horário de funcionamento (08:00 às 18:00): 2027-03-10T17:30 a 2027-03-10T18:30"}""";
    static final String ERRO_CONFLITO = """
            {"code": "TIME_CONFLICT", "message": "Horário não está disponível"}""";
    static final String ERRO_JA_CANCELADO = """
            {"code": "ALREADY_CANCELLED", "message": "Agendamento 1 já está cancelado"}""";
    static final String ERRO_CONTENT_TYPE = """
            {"code": "UNSUPPORTED_MEDIA_TYPE", "message": "Content-Type não suportado; use application/json"}""";
    static final String ERRO_BANCO = """
            {"code": "SERVICE_UNAVAILABLE", "message": "Serviço temporariamente indisponível; tente novamente"}""";

    private ExemplosOpenApi() {
    }
}
