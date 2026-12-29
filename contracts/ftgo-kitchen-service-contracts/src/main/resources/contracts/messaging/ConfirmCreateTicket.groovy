package contracts.messaging;

import static groovy.json.JsonOutput.toJson

def command = [
    type: 'net.chrisrichardson.ftgo.kitchenservice.api.ConfirmCreateTicket',
    body: '''{"ticketId":1}'''
]

org.springframework.cloud.contract.spec.Contract.make {
    name 'confirmCreateTicket'
    label 'confirmCreateTicket'
    // both sides read the command from here: the kitchen test sends it, the order test checks it
    metadata([command: command])
    input {
        triggeredBy("sendCommand(${toJson(command.type)}, ${toJson(command.body)})".toString())
    }
    outputMessage {
        sentTo('net.chrisrichardson.ftgo.orderservice.sagas.createorder.CreateOrderSaga-reply')
        headers {
            header('reply_type', 'io.eventuate.tram.commands.common.Success')
            header('reply_outcome-type', 'SUCCESS')
        }
    }
}