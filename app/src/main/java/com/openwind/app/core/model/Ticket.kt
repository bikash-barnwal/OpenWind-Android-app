package com.openwind.app.core.model

data class Ticket(
    val id: String,
    val title: String,
    val workflow: String,
    val status: String
)
