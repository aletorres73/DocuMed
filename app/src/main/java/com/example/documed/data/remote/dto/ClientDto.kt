package com.example.documed.data.remote.dto

import com.example.documed.domain.model.Client

data class ClientDto(
    val clientId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val identification: String = "",
    val birthDate: Long = 0L,
    val alerts: List<String> = emptyList(),
    val balance: Double = 0.0,
    val photoUrl: String = "",
    val searchKeywords: List<String> = emptyList()
) {
    fun toDomain(): Client {
        return Client(
            clientId = clientId,
            fullName = fullName,
            phone = phone,
            identification = identification,
            birthDate = birthDate,
            alerts = alerts,
            balance = balance,
            photoUrl = photoUrl,
            searchKeywords = searchKeywords
        )
    }

    companion object {
        fun fromDomain(client: Client): ClientDto {
            return ClientDto(
                clientId = client.clientId,
                fullName = client.fullName,
                phone = client.phone,
                identification = client.identification,
                birthDate = client.birthDate,
                alerts = client.alerts,
                balance = client.balance,
                photoUrl = client.photoUrl,
                searchKeywords = client.searchKeywords.ifEmpty {
                    client.fullName.lowercase().split(" ")
                }
            )
        }
    }
}
