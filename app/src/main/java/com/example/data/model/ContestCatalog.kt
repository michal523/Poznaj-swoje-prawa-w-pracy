package com.example.data.model

data class ContestCategoryInfo(
    val id: Int,
    val name: String,
    val shortName: String,
    val description: String,
    val legalScope: String
)

object ContestCatalog {
    val categories: List<ContestCategoryInfo> = listOf(
        ContestCategoryInfo(
            id = 1,
            name = "Przepisy ogólne",
            shortName = "Ogólne",
            description = "Zasady prawa pracy, równe traktowanie, mobbing oraz rola PIP.",
            legalScope = "Art. 1–18(3e), Art. 94(3) KP"
        ),
        ContestCategoryInfo(
            id = 2,
            name = "Stosunek pracy",
            shortName = "Stosunek pracy",
            description = "Rodzaje umów, okresy próbne, wypowiedzenia i świadectwo pracy.",
            legalScope = "Art. 22–67, Art. 97 KP"
        ),
        ContestCategoryInfo(
            id = 3,
            name = "Wynagrodzenia",
            shortName = "Wynagrodzenia",
            description = "Ochrona pensji, terminy wypłat, minimalna płaca i potrącenia.",
            legalScope = "Art. 78–93 KP"
        ),
        ContestCategoryInfo(
            id = 4,
            name = "Czas pracy",
            shortName = "Czas pracy",
            description = "Normy dobowe i tygodniowe, odpoczynki, nadgodziny oraz pora nocna.",
            legalScope = "Art. 128–151(12) KP"
        ),
        ContestCategoryInfo(
            id = 5,
            name = "Uprawnienia rodzicielskie",
            shortName = "Rodzicielstwo",
            description = "Ochrona w ciąży, urlopy macierzyńskie, ojcowskie, rodzicielskie i wychowawcze.",
            legalScope = "Art. 176–189(1) KP"
        ),
        ContestCategoryInfo(
            id = 6,
            name = "Urlopy pracownicze",
            shortName = "Urlopy",
            description = "Wymiar 20/26 dni, staż urlopowy, urlop na żądanie i okolicznościowy.",
            legalScope = "Art. 152–175 KP"
        ),
        ContestCategoryInfo(
            id = 7,
            name = "Młodociani",
            shortName = "Młodociani",
            description = "Zatrudnianie osób 15–18 lat, nauka zawodu i normy ochronne.",
            legalScope = "Art. 190–206 KP"
        ),
        ContestCategoryInfo(
            id = 8,
            name = "Niepełnosprawni",
            shortName = "Niepełnosprawni",
            description = "Skrócony czas pracy, dodatkowa przerwa i dodatkowy urlop.",
            legalScope = "Ustawa o rehabilitacji zawodowej"
        ),
        ContestCategoryInfo(
            id = 9,
            name = "Legalność zatrudnienia obywateli PL",
            shortName = "Obywatele PL",
            description = "Zgłoszenia do ZUS, status bezrobotnego i walka z pracą na czarno.",
            legalScope = "Ustawa o promocji zatrudnienia"
        ),
        ContestCategoryInfo(
            id = 10,
            name = "Legalność zatrudnienia cudzoziemców",
            shortName = "Cudzoziemcy",
            description = "Tytuły pobytowe, zezwolenia, oświadczenia i obowiązki pracodawcy.",
            legalScope = "Przepisy dot. cudzoziemców"
        ),
        ContestCategoryInfo(
            id = 11,
            name = "Praca tymczasowa",
            shortName = "Praca tymczasowa",
            description = "Agencja, pracodawca użytkownik, limity 18/36 miesięcy i zakazy.",
            legalScope = "Ustawa o pracy tymczasowej"
        ),
        ContestCategoryInfo(
            id = 12,
            name = "Agencje zatrudnienia",
            shortName = "Agencje",
            description = "Wpis do KRAZ, zakaz pobierania opłat od kandydatów i umowy.",
            legalScope = "Art. 18–19i Ustawy o promocji"
        ),
        ContestCategoryInfo(
            id = 13,
            name = "Delegowanie",
            shortName = "Delegowanie",
            description = "Warunki zatrudnienia przy świadczeniu usług w UE i zgłoszenia do PIP.",
            legalScope = "Ustawa o delegowaniu pracowników"
        ),
        ContestCategoryInfo(
            id = 14,
            name = "Kary porządkowe",
            shortName = "Kary",
            description = "Upomnienie, nagana, kara pieniężna, wysłuchanie i sprzeciw.",
            legalScope = "Art. 108–113 KP"
        ),
        ContestCategoryInfo(
            id = 15,
            name = "Wykroczenia",
            shortName = "Wykroczenia",
            description = "Katalog naruszeń z Działu XIII Kodeksu pracy i grzywny.",
            legalScope = "Art. 281–283 KP"
        ),
        ContestCategoryInfo(
            id = 16,
            name = "Bezpieczeństwo i higiena pracy",
            shortName = "BHP",
            description = "Szkolenia, badania lekarskie, ryzyko zawodowe, wypadki i ergonomia.",
            legalScope = "Art. 207–237(15) KP"
        )
    )

    val extendedCategory = ContestCategoryInfo(
        id = 17,
        name = "Wiedza ogólna",
        shortName = "Poza bazą 407",
        description = "Zagadnienia spoza zestawu 407 pytań — przydatne na etap okręgowy i centralny.",
        legalScope = "Etap okręgowy i centralny"
    )

    val allCategories: List<ContestCategoryInfo> = categories + extendedCategory

    fun byId(categoryId: Int): ContestCategoryInfo =
        allCategories.firstOrNull { it.id == categoryId } ?: categories.first()
}
