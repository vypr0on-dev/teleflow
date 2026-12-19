package com.example.data

object CountryCodes {
    val all: List<CountryCode> = listOf(
        CountryCode("United States", "+1", "US", "\uD83C\uDDFA\uD83C\uDDF8"),
        CountryCode("United Kingdom", "+44", "GB", "\uD83C\uDDEC\uD83C\uDDE7"),
        CountryCode("Canada", "+1", "CA", "\uD83C\uDDE8\uD83C\uDDE6"),
        CountryCode("Germany", "+49", "DE", "\uD83C\uDDE9\uD83C\uDDEA"),
        CountryCode("France", "+33", "FR", "\uD83C\uDDEB\uD83C\uDDF7"),
        CountryCode("Spain", "+34", "ES", "\uD83C\uDDEA\uD83C\uDDF8"),
        CountryCode("Italy", "+39", "IT", "\uD83C\uDDEE\uD83C\uDDF9"),
        CountryCode("Netherlands", "+31", "NL", "\uD83C\uDDF3\uD83C\uDDF1"),
        CountryCode("Poland", "+48", "PL", "\uD83C\uDDF5\uD83C\uDDF1"),
        CountryCode("Ukraine", "+380", "UA", "\uD83C\uDDFA\uD83C\uDDE6"),
        CountryCode("Turkey", "+90", "TR", "\uD83C\uDDF9\uD83C\uDDF7"),
        CountryCode("India", "+91", "IN", "\uD83C\uDDEE\uD83C\uDDF3"),
        CountryCode("Japan", "+81", "JP", "\uD83C\uDDEF\uD83C\uDDF5"),
        CountryCode("South Korea", "+82", "KR", "\uD83C\uDDF0\uD83C\uDDF7"),
        CountryCode("Australia", "+61", "AU", "\uD83C\uDDE6\uD83C\uDDFA"),
        CountryCode("Brazil", "+55", "BR", "\uD83C\uDDE7\uD83C\uDDF7"),
        CountryCode("Mexico", "+52", "MX", "\uD83C\uDDF2\uD83C\uDDFD"),
        CountryCode("Argentina", "+54", "AR", "\uD83C\uDDE6\uD83C\uDDF7"),
        CountryCode("Singapore", "+65", "SG", "\uD83C\uDDF8\uD83C\uDDEC"),
        CountryCode("United Arab Emirates", "+971", "AE", "\uD83C\uDDE6\uD83C\uDDEA"),
        CountryCode("Indonesia", "+62", "ID", "\uD83C\uDDEE\uD83C\uDDE9"),
        CountryCode("Philippines", "+63", "PH", "\uD83C\uDDF5\uD83C\uDDED"),
        CountryCode("Sweden", "+46", "SE", "\uD83C\uDDF8\uD83C\uDDEA"),
        CountryCode("Switzerland", "+41", "CH", "\uD83C\uDDE8\uD83C\uDDED"),
        CountryCode("South Africa", "+27", "ZA", "\uD83C\uDDFF\uD83C\uDDE6"),
        CountryCode("Nigeria", "+234", "NG", "\uD83C\uDDF3\uD83C\uDDEC"),
        CountryCode("Egypt", "+20", "EG", "\uD83C\uDDEA\uD83C\uDDEC"),
        CountryCode("Israel", "+972", "IL", "\uD83C\uDDEE\uD83C\uDDF1"),
        CountryCode("New Zealand", "+64", "NZ", "\uD83C\uDDF3\uD83C\uDDFF"),
        CountryCode("Kazakhstan", "+7", "KZ", "\uD83C\uDDF0\uD83C\uDDFF"),
    )

    val default: CountryCode = all.first()
}
