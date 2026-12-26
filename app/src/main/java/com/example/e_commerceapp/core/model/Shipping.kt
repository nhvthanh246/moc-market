package com.example.e_commerceapp.core.model

data class ShippingCarrier(val id: String, val name: String)

data class Shipment(val carrierId: String, val carrierName: String, val trackingCode: String)
