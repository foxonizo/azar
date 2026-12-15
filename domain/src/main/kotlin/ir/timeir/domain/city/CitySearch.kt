package ir.timeir.domain.city

import ir.timeir.domain.format.TextNormalizer

/**
 * City search with Persian/Arabic text normalization so a query typed with
 * either ی/ک or ي/ك matches the same city.
 */
object CitySearch {

    /**
     * Returns cities whose name or province matches [query], with prefix
     * matches ranked ahead of substring matches, limited to [limit].
     */
    fun search(query: String, cities: List<City>, limit: Int = 30): List<City> {
        val q = TextNormalizer.searchKey(query)
        if (q.isEmpty()) return cities.take(limit)

        val prefix = ArrayList<City>()
        val substring = ArrayList<City>()
        for (city in cities) {
            when {
                city.searchKey.startsWith(q) || city.provinceSearchKey.startsWith(q) -> prefix += city
                city.searchKey.contains(q) || city.provinceSearchKey.contains(q) -> substring += city
            }
        }
        // Shorter names first within each bucket for better relevance.
        val byLength = compareBy<City> { it.searchKey.length }
        return (prefix.sortedWith(byLength) + substring.sortedWith(byLength)).take(limit)
    }
}
