package com.example.app

import android.content.Context
import com.example.data.local.AurumDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.BeaApiService
import com.example.data.remote.BiquoteCalendarService
import com.example.data.remote.BlsApiService
import com.example.data.remote.FairEconomyCalendarService
import com.example.data.remote.FedRssService
import com.example.data.remote.FredApiService
import com.example.data.remote.MarketHistoryService
import com.example.data.remote.MarketProxyService
import com.example.data.remote.TreasuryFeedService
import com.example.data.repository.AurumRepository
import com.example.domain.intelligence.AiCommentaryService

class AppContainer(context: Context) {
    val database: AurumDatabase = AurumDatabase.getInstance(context)
    val preferences: UserPreferencesRepository = UserPreferencesRepository(context)
    val biquoteCalendarService: BiquoteCalendarService = BiquoteCalendarService()
    val fairEconomyCalendarService: FairEconomyCalendarService = FairEconomyCalendarService()
    val treasuryService: TreasuryFeedService = TreasuryFeedService()
    val fedRssService: FedRssService = FedRssService()
    val blsService: BlsApiService = BlsApiService()
    val fredService: FredApiService = FredApiService()
    val beaService: BeaApiService = BeaApiService()
    val marketProxyService: MarketProxyService = MarketProxyService()
    val marketHistoryService: MarketHistoryService = MarketHistoryService()
    val aiCommentaryService: AiCommentaryService = AiCommentaryService()

    val repository: AurumRepository = AurumRepository(
        context = context,
        database = database,
        preferences = preferences,
        biquoteCalendarService = biquoteCalendarService,
        fairEconomyCalendarService = fairEconomyCalendarService,
        treasuryService = treasuryService,
        fedRssService = fedRssService,
        blsService = blsService,
        fredService = fredService,
        beaService = beaService,
        marketProxyService = marketProxyService,
        marketHistoryService = marketHistoryService
    )
}
