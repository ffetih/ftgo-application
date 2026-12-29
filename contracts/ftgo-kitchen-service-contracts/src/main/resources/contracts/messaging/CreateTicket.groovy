package contracts.messaging;

import static groovy.json.JsonOutput.toJson

def command = [
    type: 'net.chrisrichardson.ftgo.kitchenservice.api.CreateTicket',
    body: '''{"orderId":99,"restaurantId":1,"ticketDetails":{"lineItems":[{"quantity":5,"menuItemId":"1","name":"Chicken Vindaloo"}]}}'''
]

org.springframework.cloud.contract.spec.Contract.make {
    name 'createTicket'
    label 'createTicket'
    // both sides read the command from here: the kitchen test sends it, the order test checks it
    metadata([command: command])
    input {
        triggeredBy("sendCommand(${toJson(command.type)}, ${toJson(command.body)})".toString())
    }
    outputMessage {
        sentTo('net.chrisrichardson.ftgo.orderservice.sagas.createorder.CreateOrderSaga-reply')
        body([
                ticketId: 99
        ])
        headers {
            header('reply_type', 'net.chrisrichardson.ftgo.kitchenservice.api.CreateTicketReply')
            header('reply_outcome-type', 'SUCCESS')
        }
    }
}