package com.titan.core.domain.text

import java.text.Normalizer

/** This text with every letter and combining accent joined into one character where Unicode has one. */
fun String.composed(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
