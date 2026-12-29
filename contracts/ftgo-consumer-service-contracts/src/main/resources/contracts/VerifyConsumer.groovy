package contracts;

import static groovy.json.JsonOutput.toJson

def command = [
    type: 'net.chrisrichardson.ftgo.consumerservice.api.ValidateOrderByConsumer',
    body: '''{"consumerId":1511300065921,"orderId":1,"orderTotal":"61.70"}'''
]

org.springframework.cloud.contract.spec.Contract.make {
    label 'verifyConsumer'
    metadata([command: command])
    input {
        triggeredBy("sendCommand(${toJson(command.type)}, ${toJson(command.body)})".toString())
    }
    outputMessage {
        sentTo('net.chrisrichardson.ftgo.orderservice.sagas.createorder.CreateOrderSaga-reply')
        body('''{}''')
        headers {
            header('reply_type', 'io.eventuate.tram.commands.common.Success')
            header('reply_outcome-type', 'SUCCESS')
        }
    }
}