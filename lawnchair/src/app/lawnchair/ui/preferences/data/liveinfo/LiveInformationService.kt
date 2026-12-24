package app.lawnchair.ui.preferences.data.liveinfo

import app.lawnchair.ui.preferences.data.liveinfo.model.LiveInformation

interface LiveInformationService {
    suspend fun getLiveInformation(endpoint: String): LiveInformation?
}
