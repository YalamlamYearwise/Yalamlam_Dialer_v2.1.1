package com.example.securedialer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/** Single on-device store (blocklist + settings). Lives in app-private storage; the app has no INTERNET permission. */
val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "secure_dialer")
