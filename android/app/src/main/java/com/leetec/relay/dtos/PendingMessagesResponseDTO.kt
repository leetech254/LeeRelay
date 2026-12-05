package com.leetec.relay.dtos

import com.leetec.relay.models.SMSPayload

class PendingMessagesResponseDTO {
    @JvmField var data: List<SMSPayload>? = null
}
