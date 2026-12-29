package com.titan.core.ui.component.titan

import androidx.compose.ui.graphics.Color
import com.titan.core.ui.R

/** The digits a run string is written in. */
internal const val FORM_DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"

/** The 96 forms, 8 per species, in species then form order. */
internal val TITAN_FORMS: List<TitanFormArt> =
    listOf(
        TitanFormArt(
            key = "iron_cub.hatchling",
            name = R.string.titan_form_iron_cub_hatchling,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 5,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 6,
            head = "QK3KYK3KPL1KQL2LSL1STL5KYL2LaL1SbL1KPM1KQM1LRM2BTM6LZM1BaM1SbM1KPN1KQN1LRN9BaN1SbN1KPO1KQO1LRO9B" +
                "aO1SbO1KPP1KQP1LRP9BaP1SbP1KPQ1KQQ1LRQ1BUQ2BYQ2BaQ1SbQ1KPR1KQR1LRR1BUR2WYR2BaR1SbR1KPS1KQS1LRS2B" +
                "TS1WUS2KWS2WYS2BaS1SbS1KPT1KQT1SRT2BTT5WYT1BZT2SbT1KQU1KRU2STU1BUU3WXU3SaU1KTV5SVW1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "",
            legLeft = "RV2KQW1KRW3DUW1KQX1KRX3DUX1KRY3K",
            legRight = "YV2KWW1KXW3DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "iron_cub.juvenile",
            name = R.string.titan_form_iron_cub_juvenile,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 1,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 11,
            head = "PG3KZG3KOH1KPH2LRH1SSH7KZH2LbH1ScH1KNI1KOI2LQI2BSI8LaI2BcI1SdI1KNJ1KOJ1SPJCBbJ2SdJ1KOK1KPKCBbK1S" +
                "cK1KNL1KOL2LQLCBcL1SdL1KNM1KOM1LPMDBcM1SdM1KNN1KON1LPN3BUN4BaN2BcN1SdN1KMO1KNO1SOO1LPO3BUO1BVO1W" +
                "WO2BaO2BcO2SeO1KNP1KOP5BTP1WUP2KWP2WYP4BcP1SdP1KNQ1KOQ1LPQ3BSQ7WZQ3BcQ1SdQ1KNR1KOR1SPR3BSR7WZR2B" +
                "bR2SdR1KOS1KPS1SQS3BTS5WYS2BaS2ScS1KPT1KQT2SST6BYT3SbT1KSU7SUV3K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "",
            legLeft = "QU2KPV1KQV3DTV1KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZU2KXV1KYV3DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "iron_cub.adult.power",
            name = R.string.titan_form_iron_cub_adult_power,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -2,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 17,
            head = "LD5KbD5KKE1KLE4LPE1SQE1KaE1KbE4LfE1SgE1KKF1KLF1LMF1BNF2WPF1BQF1SRF9KaF2LcF2WeF1BfF1SgF1KJG1KKG2L" +
                "MG3WPG2BRGALbG1BcG3WfG1BgG1ShG1KJH1KKH1SLH1BMH3WPHDBcH3WfH2ShH1KKI1KLI2BNI2WPIDBcI2WeI1BfI1SgI1K" +
                "KJ1KLJ1LMJJBfJ1SgJ1KJK1KKK2LMK4BRKABcK4BgK1ShK1KJL1KKL1LLL6BSL8BbL5BgL1ShL1KJM1KKM1LLM5BSM8BcM4B" +
                "gM1ShM1KJN1KKN1LLN1MMN4BSN1BTN1WUN2KWN2WYN2BcN3BfN1MgN1ShN1KJO1KKO1LLO1MMO5BRO9WaO5BfO1MgO1ShO1K" +
                "JP1KKP1SLP6BRP9WaP5BfP2ShP1KKQ1KLQ1SMQ5BRQ9WaQ4BeQ2SgQ1KLR1KMR2SOR4BSR7WZR3BcR3SfR1KMS2KOS3SRS8B" +
                "ZS4SdS2KRT1BST6SYT1BZT1SUU3K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "iron_cub.adult.engine",
            name = R.string.titan_form_iron_cub_adult_engine,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -5,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 13,
            head = "OA2KbA2KNB1KOB1LPB1SQB2KZB2KbB1LcB1SdB1KMC1KNC2LPC1BQC1LRC1SSC7KZC3LcC1BdC1SeC1KMD1KND1LOD3WRD1B" +
                "SD8LaD3WdD1SeD1KME1KNE1LOE3WRE9BaE3WdE1SeE1KMF1KNF1SOFEBcF2SeF1KNG1KOGEBcG1SdG1KMH1KNH2LPHEBdH1S" +
                "eH1KLI1KMI2LOIGBeI1SfI1KLJ1KMJ1LNJHBeJ1SfJ1KLK1KMK1LNK3BSK6BaK4BeK1SfK1KLL1KML1LNL3BSL1BTL1WUL2K" +
                "WL2WaL4BeL1SfL1KLM1KMM1LNM1BOM1MPM3BSM7WZM4BdM1MeM1SfM1KLN1KMN1SNN2BPN1MQN2BSN7WZN3BcN1MdN2SfN1K" +
                "MO1KNO1SOO1BPO1MQO2BSO7WZO3BcO1MdO1SeO1KNP1KOP1SPP1BQP1MRP1BSP7WZP2BbP1McP1SdP1KOQ1KPQ1SQQ4BUQ3W" +
                "XQ3BaQ2ScQ1KPR1KQR2SSR6BYR3SbR1KSS7SUT3K",
            brow = "",
            eye = "QK1ERK1WYK1EZK1WQL2EYL2E",
            smile = "",
            legLeft = "PS3KOT1KPT4DTT1KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZS3KXT1KYT4DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "iron_cub.adult.flow",
            name = R.string.titan_form_iron_cub_adult_flow,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -3,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 15,
            head = "NC3KbC3KMD1KND2LPD1SQD1KaD1KbD2LdD1SeD1KLE1KME2LOE2BQE1SRE9KaE2LcE2BeE1SfE1KLF1KMF1LNF3WQF1BRFAL" +
                "bF3WeF1SfF1KLG1KMG1LNG3WQGBBbG3WeG1SfG1KLH1KMH1SNHGBdH2SfH1KMI1KNIGBdI1SeI1KLJ1KMJ2LOJGBeJ1SfJ1K" +
                "KK1KLK2LNKIBfK1SgK1KKL1KLL1LML4BSL6BaL5BfL1SgL1KKM1KLM1LMM4BSM6BaM5BfM1SgM1KKN1KLN1LMN6BSN2WUN2K" +
                "WN3WZN6BfN1SgN1KKO1KLO1SMO5BRO9WaO4BeO2SgO1KLP1KMP1SNP4BRP9WaP3BdP2SfP1KMQ1KNQ1SOQ4BSQ3WVQ2MXQ2W" +
                "ZQ3BcQ2SeQ1KNR1KOR1SPR4BTR5WYR3BbR2SdR1KOS1KPS3SSS6BYS4ScS1KST7SUU3K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "",
            legLeft = "PT3KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZT3KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "iron_cub.titan.power",
            name = R.string.titan_form_iron_cub_titan_power,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -6,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 23,
            head = "L93Kd93KJA2KLA2LNA1SOA2KbA2KdA2LfA1SgA2KIB1KJB3LMB2BOB1LPB1SQB1KaB1KbB3LeB2BgB1LhB1SiB1KIC1KJC1L" +
                "KC1BLC3WOC1BPC1SQCBKbC1LcC1BdC3WgC1BhC1SiC1KID1KJD1LKD1BLD3WOD2BQDCLcD1BdD3WgD1BhD1SiD1KIE1KJE1L" +
                "KE1BLE3WOEFBdE3WgE1BhE1SiE1KIF1KJF1LKF1BLF3WOFFBdF3WgF1BhF1SiF1KIG1KJG1LKGNBhG1SiG1KIH1KJH1LKHNB" +
                "hH1SiH1KHI1KII2LKI4BPICBcI6BiI1SjI1KHJ1KIJ1LJJ6BQJABbJ7BiJ1SjJ1KHK1KIK1LJK5BQKABcK6BiK1SjK1KGL1K" +
                "HL1SIL1LJL5BQLABcL6BiL2SkL1KHM1KIM1BJM1MKM7BRM3WUM2KWM4WaM7BhM1MiM1SjM1KHN1KIN1LJN1MKN6BQNBWbN6B" +
                "hN1MiN1SjN1KHO1KIO1SJO7BQOBWbO6BhO2SjO1KIP1KJP1SKP6BQPBWbP5BgP2SiP1KJQ1KKQ2SMQ5BRQ9WaQ4BeQ3ShQ1K" +
                "KR2KMR2SOR7BVR1WWR6BcR3SfR2KMS2KOS3SRS8BZS4SdS2KRT9STU5K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "",
            legLeft = "MT5KLU1KMU6DSU1KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "aT5KYU1KZU6DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "iron_cub.titan.engine",
            name = R.string.titan_form_iron_cub_titan_engine,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -8,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 17,
            head = "M74Kb74KL81KM83LP81SQ81Ka81Kb83Le81Sf81KK91KL92LN92WP91BQ91SR99Ka92Lc92We91Bf91Sg91KKA1KLA1LMA1B" +
                "NA3WQA1SRA1KSA6LYA1SZA1KaA1LbA3WeA1BfA1SgA1KKB1KLB1LMB1BNB3WQB1BRB2LTB6BZB2LbB3WeB1BfB1SgB1KKC1K" +
                "LC1SMC1BNC2WPCDBcC2WeC2SgC1KLD1KMDIBeD1SfD1KLE1KME1LNEHBeE1SfE1KKF1KLF2LNFIBfF1SgF1KKG1KLG1LMGJB" +
                "fG1SgG1KJH1KKH2LMHKBgH1ShH1KJI1KKI1LLI5BSI8BcI4BgI1ShI1KJJ1KKJ1LLJ5BSJ2BUJ2KWJ4BcJ4BgJ1ShJ1KJK1K" +
                "KK1LLK1BMK1MNK5BSK7WZK6BfK1MgK1ShK1KJL1KKL1SLL6BRL9WaL5BfL2ShL1KKM1KLM2BNM1MOM3BRM9WaM4BeM1MfM1S" +
                "gM1KKN1KLN1SMN1BNN1MON3BRN9WaN4BeN1MfN1SgN1KLO1KMO1SNO1BOO1MPO2BRO9WaO3BdO1MeO1SfO1KMP1KNP1SOP5B" +
                "TP5WYP4BcP2SeP1KNQ1KOQ1SPQCBbQ2SdQ1KOR1KPR3SSR6BYR4ScR1KSS7SUT3K",
            brow = "",
            eye = "QI1ERI1WaI1EbI1WQJ2EaJ2E",
            smile = "",
            legLeft = "OS4KNT1KOT5DTT1KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "ZS4KXT1KYT5DdT1KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "iron_cub.titan.flow",
            name = R.string.titan_form_iron_cub_titan_flow,
            palette = listOf(
                Color(0xFF7A808A),
                Color(0xFF555B66),
                Color(0xFFA3A9B3),
                Color(0xFF3A3D44),
                Color(0xFFD9D4C7),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -7,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 19,
            head = "N81Kd81KL92KN91SO92Kb92Kd91Se92KKA1KLA4LPA1SQA1KaA1KbA4LfA1SgA1KJB1KKB2LMB1BNB1WOB2BQB1SRB9KaB2L" +
                "cB1BdB1WeB2BgB1ShB1KJC1KKC1LLC1BMC3WPC2BRCALbC1BcC3WfC1BgC1ShC1KJD1KKD1LLD1BMD3WPDDBcD3WfD1BgD1S" +
                "hD1KJE1KKE1SLE2BNE1WOEFBdE1WeE1BfE2ShE1KKF1KLFKBfF1SgF1KKG1KLG1LMGJBfG1SgG1KJH1KKH2LMHKBgH1ShH1K" +
                "II1KJI2LLIMBhI1SiI1KIJ1KJJ1LKJNBhJ1SiJ1KIK1KJK1LKK6BSK8BcK5BhK1SiK1KIL1KJL1LKL6BSL1BTL1WUL2KWL2W" +
                "YL2BcL5BhL1SiL1KIM1KJM1LKM7BRM9WaM7BhM1SiM1KIN1KJN1SKN7BRN9WaN6BgN2SiN1KJO1KKO1SLO6BRO9WaO5BfO2S" +
                "hO1KKP1KLP1SMP5BRP9WaP4BeP2SgP1KLQ1KMQ1SNQ5BSQ3WVQ2MXQ2WZQ4BdQ2SfQ1KMR1KNR2SPRCBbR3SeR1KNS2KPS2S" +
                "RS8BZS3ScS2KRT1BST6SYT1BZT1SUU3K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "chalk_sprite.hatchling",
            name = R.string.titan_form_chalk_sprite_hatchling,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 7,
            faceDy = 5,
            swimLift = 4,
            shadowWidth = 6,
            head = "UM3KTN1KUN2LWN1SXN1KSO1KTO2LVO2BXO1SYO1KRP1KSP2LUP4BYP1SZP1KQQ1KRQ2LTQ6BZQ1SaQ1KPR1KQR2LUR2BYR2B" +
                "aR1SbR1KPS1KQS1LRS1BUS2BYS2BaS1SbS1KPT1KQT1LRT3BUT3WXT3BaT1SbT1KPU1KQU1SRU2BTU1WWU2WYU1BZU2SbU1K" +
                "QV1KRV2STV1BUV3WXV3SaV1KTW5SVX1K",
            brow = "",
            eye = "SR2EWR2ESS2EWS2E",
            smile = "UU2K",
            legLeft = "RW2KQX1KRX3DUX1KRY3K",
            legRight = "YW2KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "chalk_sprite.juvenile",
            name = R.string.titan_form_chalk_sprite_juvenile,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 3,
            faceDy = 2,
            swimLift = 1,
            shadowWidth = 9,
            head = "UI3KTJ1KUJ2LWJ1SXJ1KSK1KTK2LVK2BXK1SYK1KRL1KSL2LUL4BYL1SZL1KQM1KRM2LTM6BZM1SaM1KPN1KQN2LSN8BaN1S" +
                "bN1KOO1KPO2LRO1BUO4BaO1BbO1ScO1KNP1KOP2LQP2BUP4BaP2BcP1SdP1KNQ1KOQ1LPQDBcQ1SdQ1KNR1KOR1LPR4BTR1W" +
                "WR2WYR4BcR1SdR1KNS1KOS1SPS4BTS5WYS3BbS2SdS1KOT1KPT1SQT3BTT5WYT2BaT2ScT1KPU1KQU2SSU3BVU1WWU2BYU3S" +
                "bU1KSV7SUW3K",
            brow = "",
            eye = "SO1ETO1WYO1EZO1WSP2EYP2E",
            smile = "UR2K",
            legLeft = "QV2KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZV2KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "chalk_sprite.adult.power",
            name = R.string.titan_form_chalk_sprite_adult_power,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = 2,
            faceDy = 2,
            swimLift = 1,
            shadowWidth = 21,
            head = "UH3KTI1KUI2LWI1SXI1KRJ2KTJ2LVJ2BXJ1SYJ2KQK1KRK3LUK4BYK1LZK1SaK1KOL2KQL2LSL8BaL1ScL1KMM2KOM2LRMAB" +
                "cM1SdM2KJN3KMN3LPN2BSN8BbN2BdN1LeN1SfN3KIO1KJO4LNO3BSO8BcO3BfO2LhO1SiO1KHP1KIP2LKP1BLP1MMP4BSP8B" +
                "cP3BfP1MgP2BiP1SjP1KHQ1KIQ1LJQ2BLQ1MMQJBfQ1MgQ2BiQ1SjQ1KHR1KIR1SJR9BSR2WWR3WZR8BhR2SjR1KIS1KJS2S" +
                "LS6BRS9WaS5BfS3SiS1KJT2KLT2SNT5BST7WZT4BdT3SgT2KLU2KNU3SQUABaU4SeU2KNV1KQV2BSV6SYV2BaV1SdV1KUW3K",
            brow = "bL1KQM1KbM1KRN1KaN1K",
            eye = "QO1ERO1WaO1EbO1WQP2EaP2E",
            smile = "UR2K",
            legLeft = "OV2KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "bV2KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "chalk_sprite.adult.engine",
            name = R.string.titan_form_chalk_sprite_adult_engine,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = 0,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 17,
            head = "UF3KTG1KUG2LWG1SXG1KSH1KTH2LVH2BXH1SYH1KRI1KSI2LUI4BYI1SZI1KQJ1KRJ2LTJ6BZJ1SaJ1KPK2KRK1LSK7BZK1S" +
                "aK2KOL1KPL3LSL8BaL1LbL1ScL1KKM2KNM1KOM2LQMCBcM1SdM1KJN1KKN2DMN1KNN2LPN1BSN6BaN3BdN1SeN1KKO2KMO2L" +
                "OO2BSO6BaO4BeO1SfO1KJP3KMP1LNP1BOP1MPPEBdP1MeP1SfP1KIQ1KJQ3DMQ1LNQ2BPQ1MQQ3BTQ1WWQ2WYQ4BcQ1MdQ1B" +
                "eQ1SfQ1KJR3KMR1SNR2BPR1MQR2BSR7WZR3BcR1MdR2SfR1KIS5KNS1SOS2BQS1MRS1BSS7WZS2BbS1McS2SeS1KHT1KIT4D" +
                "MT2KOT1SPT4BTT5WYT3BbT2SdT1KIU4KOU1KPU3SSU6BYU4ScU1KSV7SUW3K",
            brow = "",
            eye = "QN1ERN1WYN1EZN1WQO2EYO2E",
            smile = "UQ2K",
            legLeft = "PV3KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZV3KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "chalk_sprite.adult.flow",
            name = R.string.titan_form_chalk_sprite_adult_flow,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = 1,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 15,
            head = "UG3KTH1KUH2LWH1SXH1KSI1KTI2LVI2BXI1SYI1KRJ1KSJ2LUJ4BYJ1SZJ1KQK1KRK2LTK6BZK1SaK1KOL2KQL2LSL8BaL1S" +
                "bL2KMM2KOM3LRMABbM1LcM1SdM2KLN1KMN3LPN1BSN6BaN3BdN1LeN1SfN1KLO1KMO1LNO3BSO6BaO4BeO1SfO1KKP1KLP2L" +
                "NPIBfP1SgP1KKQ1KLQ1LMQ8BWQ1WXQ8BfQ1SgQ1KKR1KLR1SMR6BSR7WZR5BeR2SgR1KLS1KMS1SNS5BSS3WVS2MXS2WZS4B" +
                "dS2SfS1KMT1KNT1SOT5BTT5WYT4BcT2SeT1KNU1KOU3SRU8BZU4SdU1KMV3KQV1KRV1BSV2SUV2BWV2SYV1BZV1SaV1KcV3K" +
                "LW1KMW3SQW2LSW1STW1KUW3SXW1KYW2BaW1LcW3SfW1KKX1KLX1SMX3KPX1STX1SUX3KXX1SbX1ScX3KfX1SgX1KLY1KPY1K" +
                "TY1KXY1KbY1KfY1K",
            brow = "",
            eye = "QN1ERN1WYN1EZN1WQO2EYO2E",
            smile = "UQ2K",
            legLeft = "PV1KPW1DQX3DQY3K",
            legRight = "bV1KbW1DYX3DYY3K",
        ),
        TitanFormArt(
            key = "chalk_sprite.titan.power",
            name = R.string.titan_form_chalk_sprite_titan_power,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -1,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 25,
            head = "UE3KTF1KUF2LWF1SXF1KRG2KTG2LVG2BXG1SYG2KQH1KRH3LUH4BYH1LZH1SaH1KPI1KQI2LSI8BaI1SbI1KNJ1KPJ2LRJAB" +
                "bJ1ScJ2KLK2KNK1LPK1LQKBBcK1LdK1SeK2KJL2KLL3LOL1BQLABbL3BeL1LfL1SgL2KHM2KJM3LMM2BQMABcM4BgM1LhM1S" +
                "iM2KGN1KHN3LKN4BQNABcN6BiN1LjN1SkN1KFO1KGO2LIO1BJO1MKONBhO1MiO2BkO1SlO1KFP1KGP1LHP2BJP1MKPABWPBB" +
                "hP1MiP2BkP1SlP1KFQ1KGQ1SHQABRQ9WaQ9BjQ2SlQ1KGR1KHR2SJR7BQRBWbR6BhR3SkR1KHS2KJS1SKS7BRS9WaS6BgS2S" +
                "iS2KJT1KKT3SNT5BST7WZT4BdT4ShT1KKU3KNU3SQUABaU4SeU3KQV1BRV8SZV1BaV1STW5K",
            brow = "OJ1KOK1KbK1KPL1KaL1K",
            eye = "OM1EPM1WaM1EbM1WON2EaN2E",
            smile = "UP2K",
            legLeft = "MV4KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "bV4KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "chalk_sprite.titan.engine",
            name = R.string.titan_form_chalk_sprite_titan_engine,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -3,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 21,
            head = "UC3KTD1KUD2LWD1SXD1KSE1KTE2LVE2BXE1SYE1KRF1KSF2LUF4BYF1SZF1KQG1KRG2LTG6BZG1SaG1KPH1KQH2LSH8BaH1S" +
                "bH1KOI1KPI2LRIABbI1ScI1KMJ2KOJ2LQJCBcJ1SdJ2KIK2KLK1KMK3LPKEBdK1LeK1SfK1KHL1KIL2DKL1KLL2LNL3BSL8B" +
                "cL3BfL1SgL1KIM3KLM1LMM4BSM8BcM3BfM1SgM1KHN3KKN2LMN1MNNIBfN1MgN1ShN1KGO1KHO3DKO1LLO9BWOABgO1ShO1K" +
                "HP3KKP3BNP1MOP5BTP5WYP6BeP1MfP1BgP1ShP1KGQ4KKQ1SLQ2BNQ1MOQ4BSQ7WZQ5BeQ1MfQ2ShQ1KFR1KGR4DKR1KLR1S" +
                "MR2BOR1MPR2BRR9WaR3BdR1MeR2SgR1KGS4KLS1KMS1SNS5BSS7WZS4BdS2SfS1KMT1KNT1SOT6BUT3WXT5BcT2SeT1KNU1K" +
                "OU3SRU8BZU4SdU1KRV1BSV6SYV1BZV1SUW3K",
            brow = "",
            eye = "QL1ERL1WaL1EbL1WQM2EaM2E",
            smile = "UO2K",
            legLeft = "OV3KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "aV3KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "chalk_sprite.titan.flow",
            name = R.string.titan_form_chalk_sprite_titan_flow,
            palette = listOf(
                Color(0xFFE4E0EC),
                Color(0xFFB4ACC6),
                Color(0xFFFFFFFF),
                Color(0xFF9E96B4),
                Color(0xFFFFFFFF),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -2,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 19,
            head = "UD3KTE1KUE2LWE1SXE1KSF1KTF2LVF2BXF1SYF1KRG1KSG2LUG4BYG1SZG1KQH1KRH2LTH6BZH1SaH1KOI2KQI2LSI8BaI1S" +
                "bI2KMJ2KOJ3LRJABbJ1LcJ1SdJ2KLK1KMK3LPKEBdK1LeK1SfK1KKL1KLL2LNLIBfL1SgL1KJM1KKM2LMM4BSM8BcM4BgM1S" +
                "hM1KIN1KJN2LLN5BSN8BcN5BhN1SiN1KIO1KJO1LKONBhO1SiO1KIP1KJP1LKP9BTP1WWP2WYP9BhP1SiP1KIQ1KJQ1SKQ7B" +
                "RQ9WaQ6BgQ2SiQ1KJR1KKR1SLR6BRR9WaR5BfR2ShR1KKS1KLS1SMS5BRS4WVS2MXS3WaS4BeS2SgS1KLT1KMT2SOT5BTT5W" +
                "YT4BcT3SfT1KMU2KOU3SRU8BZU4SdU2KKV3KOV3KRV3BUV2SWV3BZV1SaV3KeV3KJW1KKW3SNW1KOW3LSW3SVW1KWW2SYW1B" +
                "aW2LcW1SdW1KeW3ShW1KIX1KJX1SKX3KNX1SRX1SUX1KVX1SWX1KZX1SdX1SeX3KhX1SiX1KJY1KNY1KRY1KVY1KZY1KdY1K" +
                "hY1K",
            brow = "",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "UP2K",
            legLeft = "RW1DOX3MSX1MTX1KOY3KSY1K",
            legRight = "ZW1DXX1KYX1MaX3MYY1KaY3K",
        ),
        TitanFormArt(
            key = "rope_hare.hatchling",
            name = R.string.titan_form_rope_hare_hatchling,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = -2,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 6,
            head = "SD3KWD3KRE1KSE3DVE1KWE3DZE1KRF1KSF3DVF1KWF3DZF1KRG1KSG1LTG1BUG1SVG2KXG1BYG1SZG1KRH1KSH1LTH1WUH1S" +
                "VH2KXH1WYH1SZH1KRI1KSI1LTI1WUI1SVI2KXI1WYI1SZI1KRJ1KSJ1LTJ1WUJ1SVJ2KXJ1WYJ1SZJ1KRK1KSK1LTK1WUK1S" +
                "VK2KXK1WYK1SZK1KRL1KSL1LTL1WUL1SVL2KXL1WYL1SZL1KRM1KSM1LTM2BVM3LYM1SZM1KQN1KRN2LTN6BZN1SaN1KPO1K" +
                "QO2LSO8BaO1SbO1KPP1KQP1LRP9BaP1SbP1KPQ1KQQ1LRQ1BUQ2BYQ2BaQ1SbQ1KPR1KQR1LRR1BUR2WYR2BaR1SbR1KPS1K" +
                "QS1LRS3BUS1WVS1DWS1WXS3BaS1SbS1KPT1KQT1SRT3BUT3WXT2BZT2SbT1KQU1KRU2STU4BXU3SaU1KTV5SVW1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "",
            legLeft = "RV2KQW1KRW3DUW1KQX1KRX3DUX1KRY3K",
            legRight = "YV2KWW1KXW3DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "rope_hare.juvenile",
            name = R.string.titan_form_rope_hare_juvenile,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = -9,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 11,
            head = "R63KX63KQ71KR73DU71KW71KX73Da71KQ81KR83DU81KW81KX83Da81KQ91KR91LS91BT91SU91KX91KY91BZ91Sa91KQA1K" +
                "RA1LSA1WTA1SUA1KXA1KYA1WZA1SaA1KQB1KRB1LSB1WTB1SUB1KXB1KYB1WZB1SaB1KQC1KRC1LSC1WTC1SUC1KXC1KYC1W" +
                "ZC1SaC1KQD1KRD1LSD1WTD1SUD1KXD1KYD1WZD1SaD1KQE1KRE1LSE1WTE1SUE1KXE1KYE1WZE1SaE1KQF1KRF1LSF1WTF1S" +
                "UF1KXF1KYF1WZF1SaF1KQG1KRG1LSG1WTG1SUG1KXG1KYG1WZG1SaG1KQH1KRH1LSH1WTH1SUH4KYH1WZH1SaH1KQI1KRI1L" +
                "SI2BUI5LZI1SaI1KPJ1KQJ2LSJ8BaJ1SbJ1KOK1KPK2LRKABbK1ScK1KNL1KOL2LQLCBcL1SdL1KNM1KOM1LPMDBcM1SdM1K" +
                "NN1KON1LPN3BUN4BaN2BcN1SdN1KMO1KNO1SOO1LPO3BUO4BaO2BcO2SeO1KNP1KOP6BUP1WVP1DWP1WXP5BcP1SdP1KNQ1K" +
                "OQ1LPQ4BTQ5WYQ4BcQ1SdQ1KNR1KOR1SPR4BTR5WYR3BbR2SdR1KOS1KPS1SQS5BVS1WWS4BaS2ScS1KPT1KQT2SST6BYT3S" +
                "bT1KSU7SUV3K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "",
            legLeft = "QU2KPV1KQV3DTV1KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZU2KXV1KYV3DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "rope_hare.adult.power",
            name = R.string.titan_form_rope_hare_adult_power,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -11,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 23,
            head = "P43KZ43KO51KP53DS51KY51KZ53Dc51KO61KP63DS61KY61KZ63Dc61KP71KQ71BR71SS71KY71KZ71La71Bb71Sc71KP81K" +
                "Q81WR81SS81KY81KZ81La81Wb81Sc81KP91KQ91WR91SS91KY91KZ91La91Wb91Sc91KPA1KQA1WRA1SSA1KYA1KZA1LaA1W" +
                "bA1ScA1KPB1KQB1WRB1SSB1KYB1KZB1LaB1WbB1ScB1KPC1KQC1WRC1SSC1KYC1KZC1LaC1WbC1ScC1KPD1KQD1WRD1SSD1K" +
                "YD1KZD1LaD1WbD1ScD1KPE1KQE1WRE1SSE1KYE1KZE1LaE1WbE1ScE1KPF1KQF1WRF1SSF7KZF1LaF1WbF1ScF1KOG2KQG1L" +
                "RG1BSG8LaG1BbG1ScG1KMH2KOH3LRHBBcH1SdH2KLI1KMI3LPIEBdI1LeI1SfI1KKJ1KLJ2LNJIBfJ1SgJ1KJK1KKK2LMK4B" +
                "RKABcK4BgK1ShK1KJL1KKL1LLL6BSL8BbL5BgL1ShL1KJM1KKM1LLM5BSM8BcM4BgM1ShM1KJN1KKN1LLN1MMN4BSN3BVN1M" +
                "WN4BcN3BfN1MgN1ShN2KJO1KKO1DLO1MMO6BSO7WZO6BfO1MgO1ShO1KiO1DjO1KIP1KJP1DKP1SLP7BSP7WZP6BfP2ShP1K" +
                "iP1DjP1KHQ1KIQ1DJQ2KLQ1SMQ6BSQ7WZQ5BeQ2SgQ2KiQ1DjQ1KIR1KLR1KMR2SOREBcR3SfR1KiR2KHS1KIS1DJS1KMS2K" +
                "OS3SRS8BZS4SdS2KiS1KjS1DkS1KHT1KIT1DJT1KRT1BST6SYT1BZT1SjT1KkT1DlT1KIU1KUU3KkU1K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "rope_hare.adult.engine",
            name = R.string.titan_form_rope_hare_adult_engine,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -12,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 13,
            head = "S37KR41KS47DZ41KQ51KR52DT55KY52Da51KP61KQ61DR62KY62Ka61Db61KQ73KY73KP81KQ83DT81KX81KY83Db81KP91K" +
                "Q93DT91KX91KY93Db91KQA1KRA1BSA1STA1KXA1KYA1LZA1BaA1SbA1KQB1KRB1WSB1STB1KXB1KYB1LZB1WaB1SbB1KQC1K" +
                "RC1WSC1STC5KYC1LZC1WaC1SbC1KQD1KRD1LSD1BTD6LZD1BaD1SbD1KPE1KQE2LSE8BaE1SbE1KOF1KPF2LRFABbF1ScF1K" +
                "NG1KOG2LQGCBcG1SdG1KMH1KNH2LPHEBdH1SeH1KLI1KMI2LOIGBeI1SfI1KLJ1KMJ1LNJHBeJ1SfJ1KLK1KMK1LNK3BSK6B" +
                "aK4BeK1SfK1KLL1KML1LNL3BSL3BVL1MWL2BaL4BeL1SfL1KLM1KMM1LNM1BOM1MPM4BTM5WYM5BdM1MeM1SfM1KLN1KMN1S" +
                "NN2BPN1MQN2BSN7WZN3BcN1MdN2SfN1KMO1KNO1SOO1BPO1MQO3BTO5WYO4BcO1MdO1SeO1KNP1KOP1SPP1BQP1MRP3BUP3W" +
                "XP4BbP1McP1SdP1KOQ1KPQ1SQQABaQ2ScQ1KPR1KQR2SSR6BYR3SbR1KSS7SUT3K",
            brow = "",
            eye = "QK1ERK1WYK1EZK1WQL2EYL2E",
            smile = "",
            legLeft = "PS3KOT1KPT4DTT1KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZS3KXT1KYT4DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "rope_hare.adult.flow",
            name = R.string.titan_form_rope_hare_adult_flow,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -12,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 15,
            head = "Q33KY33KP41KQ43DT41KX41KY43Db41KP51KQ53DT51KX51KY53Db51KP61KQ61LR61BS61ST61KY61KZ61Ba61Sb61KP71K" +
                "Q71LR71WS71ST71KY71KZ71Wa71Sb71KP81KQ81LR81WS81ST81KY81KZ81Wa81Sb81KP91KQ91LR91WS91ST91KY91KZ91W" +
                "a91Sb91KPA1KQA1LRA1WSA1STA1KYA1KZA1WaA1SbA1KPB1KQB1LRB1WSB1STB1KYB1KZB1WaB1SbB1KPC1KQC1LRC1WSC1S" +
                "TC1KYC1KZC1WaC1SbC1KPD1KQD1LRD1WSD1STD1KYD1KZD1WaD1SbD1KPE1KQE1LRE1WSE1STE6KZE1WaE1SbE1KPF1KQF1L" +
                "RF2BTF7LaF1SbF1KOG1KPG2LRGABbG1ScG1KNH1KOH2LQHCBcH1SdH1KMI1KNI2LPIEBdI1SeI1KLJ1KMJ2LOJGBeJ1SfJ1K" +
                "KK1KLK2LNKIBfK1SgK1KKL1KLL1LML4BSL6BaL5BfL1SgL1KKM1KLM1LMM4BSM6BaM5BfM1SgM1KKN1KLN1LMN7BTN2WVN1M" +
                "WN2WYN7BfN1SgN1KKO1KLO1SMO6BSO7WZO5BeO2SgO1KLP1KMP1SNP5BSP7WZP4BdP2SfP1KMQ1KNQ1SOQ5BTQ2WVQ2MXQ1W" +
                "YQ4BcQ2SeQ1KNR1KOR1SPRCBbR2SdR1KOS1KPS3SSS6BYS4ScS1KST7SUU3K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "",
            legLeft = "PT3KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZT3KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "rope_hare.titan.power",
            name = R.string.titan_form_rope_hare_titan_power,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -12,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 25,
            head = "O33Ka33KN41KO43DR41KZ41Ka43Dd41KN51KO53DR51KZ51Ka53Dd51KO61KP61BQ61SR61KZ61Ka61Lb61Bc61Sd61KO71K" +
                "P71WQ71SR71KZ71Ka71Lb71Wc71Sd71KO81KP81WQ81SR81KZ81Ka81Lb81Wc81Sd81KO91KP91WQ91SR91KZ91Ka91Lb91W" +
                "c91Sd91KOA1KPA1WQA1SRA1KZA1KaA1LbA1WcA1SdA1KOB1KPB1WQB1SRB1KZB1KaB1LbB1WcB1SdB1KOC1KPC1WQC1SRC9K" +
                "aC1LbC1WcC1SdC1KOD1KPD1LQD1BRDALbD1BcD1SdD1KME2KOE2LQECBcE1SdE2KKF2KMF3LPFEBdF1LeF1SfF2KJG1KKG3L" +
                "NGIBfG1LgG1ShG1KIH1KJH2LLHMBhH1SiH1KHI1KII2LKI4BPICBcI6BiI1SjI1KHJ1KIJ1LJJ6BQJABbJ7BiJ1SjJ1KHK1K" +
                "IK1LJK5BQKABcK6BiK1SjK1KGL1KHL1SIL1LJL5BQLABcL6BiL2SkL1KHM1KIM1BJM1MKM9BTM2WVM1MWM2WYM9BhM1MiM1S" +
                "jM2KHN1KIN1DJN1MKN7BRN9WaN7BhN1MiN1SjN1KkN1DlN1KGO1KHO1DIO1SJO8BRO9WaO7BhO2SjO1KkO1DlO1KGP1KHP1D" +
                "IP1KJP1SKP8BSP7WZP7BgP2SiP2KkP1DlP1KGQ1KHQ1DIQ2KKQ2SMQ8BUQ3WXQ7BeQ3ShQ1KjQ1KkQ1DlQ1KGR1KHR1DIR1K" +
                "KR2KMR2SOREBcR3SfR2KjR1KkR1DlR1KFS1KGS1DHS1KMS2KOS3SRS8BZS4SdS2KjS1KkS1DlS1KGT1KRT9SkT1KTU5K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "",
            legLeft = "MT5KLU1KMU6DSU1KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "aT5KYU1KZU6DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "rope_hare.titan.engine",
            name = R.string.titan_form_rope_hare_titan_engine,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -12,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 17,
            head = "S37KQ42KS47DZ42KP51KQ52DS57KZ52Db51KO61KP61DQ62KZ62Kb61Dc61KP73KZ73KO81KP83DS81KY81KZ83Dc81KO91K" +
                "P93DS97KZ93Dc91KPA1KQA2BSA8LaA1BbA1ScA1KOB1KPB2LRBABbB1ScB1KNC1KOC2LQCCBcC1SdC1KMD1KND2LPDEBdD1S" +
                "eD1KLE1KME2LOEGBeE1SfE1KKF1KLF2LNFIBfF1SgF1KKG1KLG1LMGJBfG1SgG1KJH1KKH2LMHKBgH1ShH1KJI1KKI1LLI5B" +
                "SI8BcI4BgI1ShI1KJJ1KKJ1LLJ5BSJ3BVJ1MWJ4BcJ4BgJ1ShJ1KJK1KKK1LLK1BMK1MNK7BUK3WXK8BfK1MgK1ShK1KJL1K" +
                "KL1SLL7BSL7WZL6BfL2ShL1KKM1KLM2BNM1MOM4BSM7WZM5BeM1MfM1SgM1KKN1KLN1SMN1BNN1MON4BSN7WZN5BeN1MfN1S" +
                "gN1KLO1KMO1SNO1BOO1MPO4BTO5WYO5BdO1MeO1SfO1KMP1KNP1SOPEBcP2SeP1KNQ1KOQ1SPQCBbQ2SdQ1KOR1KPR3SSR6B" +
                "YR4ScR1KSS7SUT3K",
            brow = "",
            eye = "QI1ERI1WaI1EbI1WQJ2EaJ2E",
            smile = "",
            legLeft = "OS4KNT1KOT5DTT1KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "ZS4KXT1KYT5DdT1KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "rope_hare.titan.flow",
            name = R.string.titan_form_rope_hare_titan_flow,
            palette = listOf(
                Color(0xFFC9A27E),
                Color(0xFF9C7656),
                Color(0xFFE6C6A5),
                Color(0xFF2E2E33),
                Color(0xFFF3E6D6),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -12,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 19,
            head = "P33KZ33KO41KP43DS41KY41KZ43Dc41KO51KP53DS51KY51KZ53Dc51KO61KP61LQ61BR61SS61KY61KZ61La61Bb61Sc61K" +
                "O71KP71LQ71WR71SS71KY71KZ71La71Wb71Sc71KO81KP81LQ81WR81SS81KY81KZ81La81Wb81Sc81KO91KP91LQ91WR91S" +
                "S91KY91KZ91La91Wb91Sc91KOA1KPA1LQA1WRA1SSA1KYA1KZA1LaA1WbA1ScA1KOB1KPB1LQB1WRB1SSB7KZB1LaB1WbB1S" +
                "cB1KOC1KPC1LQC2BSC8LaC1BbC1ScC1KND2KPD1LQDBBbD1ScD2KME1KNE3LQECBcE1LdE1SeE1KLF1KMF2LOFGBeF1SfF1K" +
                "KG1KLG2LNGIBfG1SgG1KJH1KKH2LMHKBgH1ShH1KII1KJI2LLIMBhI1SiI1KIJ1KJJ1LKJNBhJ1SiJ1KIK1KJK1LKK6BSK8B" +
                "cK5BhK1SiK1KIL1KJL1LKL6BSL3BVL1MWL4BcL5BhL1SiL1KIM1KJM1LKM9BTM5WYM9BhM1SiM1KIN1KJN1SKN8BSN7WZN7B" +
                "gN2SiN1KJO1KKO1SLO7BSO7WZO6BfO2ShO1KKP1KLP1SMP6BSP7WZP5BeP2SgP1KLQ1KMQ1SNQ8BVQ2MXQ6BdQ2SfQ1KMR1K" +
                "NR2SPRCBbR3SeR1KNS2KPS2SRS8BZS3ScS2KRT1BST6SYT1BZT1SUU3K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "roller_pup.hatchling",
            name = R.string.titan_form_roller_pup_hatchling,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 6,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 6,
            head = "QLBKPM1KQMALaM1SbM1KPN1KQN1LRN2DTN5BYN2DaN1SbN1KOO1KPO1LQO3DTO4BXO3DaO1SbO1KOP1KPP1SQP3DTP4SXP3D" +
                "aP1SbP1KOQ1KPQ1LQQ2DUQ2BYQ2DaQ1SbQ1KOR1KPR1LQR1BRR1DUR2KYR2DaR1SbR1KOS1KPS4STS5WYS3SbS1KOT1KPT1S" +
                "QT4BUT3WXT3BaT1SbT1KPU1KQUABaU1SbU1KPV1KQVBSbV1KVW1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "",
            legLeft = "QW1KRW3DUW1KQX1KRX3DUX1KRY3K",
            legRight = "WW1KXW3DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "roller_pup.juvenile",
            name = R.string.titan_form_roller_pup_juvenile,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 2,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 10,
            head = "OHFKNI1KOIELcI1SdI1KNJ1KOJ1LPJ2DRJ9BaJ2DcJ1SdJ1KMK1KNK1LOK3DRK8BZK3DcK1SdK1KML1KNL1SOL3DRL8SZL3D" +
                "cL1SdL1KMM1KNM1LOM3DRM8BZM3DcM1SdM1KMN1KNN1LON3DRN1BUN4BaN2DcN1SdN1KMO1KNO1SOO3DRO1SUO2KWO2SaO2D" +
                "cO1SdO1KMP1KNP1LOP5BTP5WYP4BcP1SdP1KMQ1KNQ1LOQ5BTQ5WYQ4BcQ1SdQ1KMR1KNR6STR5WYR5SdR1KMS1KNS1SOSEB" +
                "cS1SdS1KNT1KOTEBcT1SdT1KNU1KOUFSdU1KOV1KUV3KcV1K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "",
            legLeft = "PV1KQV3DTV1KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "XV1KYV3DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "roller_pup.adult.power",
            name = R.string.titan_form_roller_pup_adult_power,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = 0,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 18,
            head = "MFJKKG2KMGILeG1SfG2KJH1KKH1LLH2DNHHBeH2DgH1ShH1KJI1KKI3DNIGBdI3DgI1ShI1KJJ1KKJ3DNJGSdJ3DgJ1ShJ1K" +
                "IK1KJK1LKK3DNK3BRKABcK1BdK3DgK1ShK1KIL1KJL1LKL3DNL4BSL8BbL2BdL3DgL1ShL1KIM1KJM1SKM3DNM3SSM2SUM2K" +
                "WM4ScM1SdM3DgM1ShM1KIN1KJN1LKN1BLN1MMN1DNN3BSN1BTN5WYN2BcN2BeN1DfN1MgN1ShN1KIO1KJO1LKO1BLO1MMO6B" +
                "SO7WZO6BfO1MgO1ShO1KIP1KJP9SSP7WZP8ShP1KJQ1KKQ9BTQ5WYQ8BgQ1ShQ1KJR1KKR1LLRLBgR1ShR1KJS1KKSNShS1K" +
                "KT2KMT2SOT4BST6SYT4BcT3SfT2KMU1KUU3KeU1K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "roller_pup.adult.engine",
            name = R.string.titan_form_roller_pup_adult_engine,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -3,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 13,
            head = "NCHKMD1KNDGLdD1SeD1KLE1KME1LNE3DQEBBbE3DeE1SfE1KLF1KMF1LNF3DQFBBbF3DeF1SfF1KLG1KMG1SNG3DQGBSbG3D" +
                "eG1SfG1KLH1KMH1LNH3DQHBBbH3DeH1SfH1KLI1KMI1LNI3DQIBBbI3DeI1SfI1KLJ1KMJ1SNJ3DQJBSbJ3DeJ1SfJ1KLK1K" +
                "MK1LNK3DSK2BUK2KWK2BaK1BbK3DeK1SfK1KLL1KML1LNL3DSL2BUL3WXL1BaL1BbL3DeL1SfL1KLM1KMM2SOM1MPM3SSM7W" +
                "ZM4SdM1MeM1SfM1KLN1KMN1LNN2BPN1MQN2BSN7WZN3BcN1MdN1BeN1SfN1KLO1KMO1LNO2BPO1MQO3BTO5WYO4BcO1MdO1B" +
                "eO1SfO1KLP1KMP4SQP1MRPASbP1McP3SfP1KLQ1KMQ1LNQHBeQ1SfQ1KLR1KMR1SNRGBdR2SfR1KMS1KNSHSeS1KNT1KUT3K" +
                "dT1K",
            brow = "",
            eye = "QK1ERK1WYK1EZK1WQL2EYL2E",
            smile = "",
            legLeft = "OT1KPT4DTT1KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XT1KYT4DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "roller_pup.adult.flow",
            name = R.string.titan_form_roller_pup_adult_flow,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -1,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 18,
            head = "MEJKLF1KMFILeF1SfF1KKG1KLG1LMG3DPGDBcG3DfG1SgG1KKH1KLH1LMH3DPHDBcH3DfH1SgH1KiH1KKI1KLI1SMI3DPIDS" +
                "cI3DfI1SgI2KiI1DjI1KKJ1KLJ1LMJ3DPJDBcJ3DfJ1SgJ2KiJ1DjJ1KKK1KLK1LMK3DPKDBcK3DfK1SgK1KhK1DiK1KKL1K" +
                "LL1SML3DPL1SSL6SaL2ScL3DfL1SgL1KhL1DiL1KKM1KLM1LMM3DPM1BSM2BUM2KWM2BaM2BcM3DfM1SgM1KhM1DiM1KKN1K" +
                "LN1LMN6BSN7WZN7BgN1DhN1KKO1KLO7SSO7WZO7SgO1DhO1KKP1KLP1LMP6BSP7WZP6BfP1SgP1KKQ1KLQ1LMQ8BUQ1WVQ2M" +
                "XQ8BfQ1SgQ1KKR1KLRLSgR1KKS1KLS1SMSIBeS2SgS1KLT1KMT3SPT3BST6SYT3BbT4SfT1KMU2KUU3KdU2K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "",
            legLeft = "OU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "roller_pup.titan.power",
            name = R.string.titan_form_roller_pup_titan_power,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -3,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 22,
            head = "KCNKID2KKDMLgD1ShD2KHE1KIE1LJE2DLELBgE2DiE1SjE1KHF1KIF3DLFKBfF3DiF1SjF1KHG1KIG3DLGKSfG3DiG1SjG1K" +
                "GH1KHH1LIH3DLHKBfH3DiH1SjH1KGI1KHI1LII3DLI3BPICBcI3BfI3DiI1SjI1KGJ1KHJ1SIJ3DLJ4SQJASbJ4SfJ3DiJ1S" +
                "jJ1KGK1KHK1LIK3DLK3BQKABcK3BfK3DiK1SjK1KGL1KHL1LIL3DLL3BQL4BUL2KWL4BcL3BfL3DiL1SjL1KGM1KHM2SJM1M" +
                "KM8SSM7WZM8ShM1MiM1SjM1KGN1KHN1LIN1BJN1MKN7BRN9WaN7BhN1MiN1SjN1KGO1KHO1LIO9BRO9WaO8BiO1SjO1KGP1K" +
                "HPBSSP7WZPASjP1KHQ1KIQQBiQ1SjQ1KHR1KIR1LJRPBiR1SjR1KHS1KISRSjS1KIT2KKT2SMT5BRT8SZT5BeT3ShT2KKU1K" +
                "TU5KgU1K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "",
            legLeft = "LU1KMU6DSU1KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "YU1KZU6DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "roller_pup.titan.engine",
            name = R.string.titan_form_roller_pup_titan_engine,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -6,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 17,
            head = "L9LKKA1KLAKLfA1SgA1KJB1KKB1LLB3DOBFBdB3DgB1ShB1KJC1KKC1LLC3DOCFBdC3DgC1ShC1KJD1KKD1SLD3DODFSdD3D" +
                "gD1ShD1KJE1KKE1LLE3DOEFBdE3DgE1ShE1KJF1KKF1LLF3DOFFBdF3DgF1ShF1KJG1KKG1SLG3DOGFSdG3DgG1ShG1KJH1K" +
                "KH1LLH3DOHFBdH3DgH1ShH1KJI1KKI1LLI3DOI2BSI2BUI2KWI4BcI1BdI3DgI1ShI1KJJ1KKJ1SLJ3DOJ2SSJ8ScJ1SdJ3D" +
                "gJ1ShJ1KJK1KKK1LLK1BMK1MNK6BTK5WYK7BfK1MgK1ShK1KJL1KKL1LLL7BSL7WZL7BgL1ShL1KJM1KKM3SNM1MOM4SSM7W" +
                "ZM5SeM1MfM2ShM1KJN1KKN1LLN2BNN1MON4BSN7WZN5BeN1MfN1BgN1ShN1KJO1KKO1LLO3BOO1MPO5BUO3WXO6BdO1MeO2B" +
                "gO1ShO1KJP1KKPNShP1KJQ1KKQ1LLQLBgQ1ShQ1KJR1KKR1SLRKBfR2ShR1KKS1KLSLSgS1KLT2KUT3KeT2K",
            brow = "",
            eye = "QI1ERI1WaI1EbI1WQJ2EaJ2E",
            smile = "",
            legLeft = "NT1KOT5DTT1KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XT1KYT5DdT1KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "roller_pup.titan.flow",
            name = R.string.titan_form_roller_pup_titan_flow,
            palette = listOf(
                Color(0xFF4F7CC2),
                Color(0xFF375C94),
                Color(0xFF79A2DE),
                Color(0xFF263F66),
                Color(0xFFE9EEF6),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -4,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 22,
            head = "LBLKKC1KLCKLfC1SgC1KJD1KKD3DNDHBeD3DhD1KIE1KJE1LKE3DNEHBeE3DhE1SiE1KIF1KJF1SKF3DNFHSeF3DhF1SiF1K" +
                "kF1KIG1KJG1LKG3DNGHBeG3DhG1SiG2KkG1DlG1KIH1KJH1LKH3DNHHBeH3DhH1SiH2KkH1DlH1KII1KJI1SKI3DNIHSeI3D" +
                "hI1SiI1KjI1DkI1KIJ1KJJ1LKJ3DNJHBeJ3DhJ1SiJ1KjJ1DkJ1KIK1KJK1LKK3DNK3BSK2BUK2KWK4BcK2BeK3DhK1SiK1K" +
                "jK1DkK1KIL1KJL1SKL3DNL3SSL1STL5WYL2ScL2SeL3DhL1SiL1KjL1DkL1KIM1KJM1LKM8BSM7WZM9BiM1DjM1KIN1KJN1L" +
                "KN7BRN9WaN7BhN1SiN1DjN1KIO1KJO9SSO7WZO9SiO1KIP1KJP1LKP9BTP5WYP9BhP1SiP1KIQ1KJQ1LKQBBVQ2MXQABhQ1S" +
                "iQ1KIR1KJRPSiR1KJS1KKS1SLSKBfS2ShS1KKT1KLT3SOT4BST6SYT4BcT4SgT1KLU2KUU3KeU2K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "plate_tortoise.hatchling",
            name = R.string.titan_form_plate_tortoise_hatchling,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 7,
            faceDy = 7,
            swimLift = 6,
            shadowWidth = 11,
            head = "SM7KQN2KSN7DZN2KOO2KQO3DTO5WYO3DbO2KNP1KOP3DRP3WUP3DXP3WaP3DdP1KNQ1KOQ2DQQ2WSQ3DVQ1WWQ3DZQ2WbQ2D" +
                "dQ1KMR1KNR7DUR3BXR7DeR1KMS1KNS5DSS7BZS4DdS1KNT1KOT3DRT1BUT2BYT2BaT3DdT1KOU2KQU1DRU1SUU2BYU2SaU1D" +
                "bU2KQV2KSV1STV4BXV2SZV2KTW1SWW2S",
            brow = "",
            eye = "ST2EWT2ESU2EWU2E",
            smile = "UW2KVX1K",
            legLeft = "RW2KQX1KRX3DUX1KRY3K",
            legRight = "YW2KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "plate_tortoise.juvenile",
            name = R.string.titan_form_plate_tortoise_juvenile,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 3,
            faceDy = 5,
            swimLift = 4,
            shadowWidth = 14,
            head = "RI9KPJ2KRJ9DaJ2KNK2KPK6DVK1WWK6DcK2KML1KNL4DRL9WaL4DeL1KLM1KMM3DPM4WTM5DYM4WcM3DfM1KLN1KMN2DON3W" +
                "RN4DVN1WWN4DaN3WdN2DfN1KKO1KLOADVO1BWO9DfO1KKP1KLP7DSP7BZP6DfP1KKQ1KLQ5DQQBBbQ4DfQ1KLR2KNR3DQR2B" +
                "UR4BaR1BbR3DeR1KNS1KOS2DQS2BUS4BaS1BbS2DdS1KOT1KPT1DQT1SRT8BZT2SbT1DcT1KPU2KRU1SSU2BWU2BYU2SaU2K" +
                "SV7SUW3K",
            brow = "",
            eye = "SR1ETR1WYR1EZR1WSS2EYS2E",
            smile = "UU2K",
            legLeft = "QV2KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZV2KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "plate_tortoise.adult.power",
            name = R.string.titan_form_plate_tortoise_adult_power,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -3,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 22,
            head = "RC8KQD1KRD8DZD1KRE3KUE2MWE3KTF1KUF2MWF1KQG4KUG2MWG5KMH4KQHBDbH4KKI2KMIJDfI2KJJ1KKJ5DPJDWcJ5DhJ1K" +
                "IK1KJK4DNK5WSK7DZK5WeK4DiK1KHL1KIL4DML4WQLBDbL4WfL4DjL1KHM1KIM3DLM4WPM3DSM7WZM3DcM4WgM3DjM1KGN1K" +
                "HNADRN9BaN9DjN1KGO1KHO4DLO1MMO3DPO1BROABcO3DfO1MgO3DjO1KHP1KIP3DLP1MMP1WNP4BSP8BbP3BeP1WfP1MgP3D" +
                "jP1KIQ1KJQ4DNQ3BSQ8BcQ2BeQ4DiQ1KJR2KLR2DNR3BSR8BcR1BdR1SeR2DgR2KLS2KNS1SOSEBcS2SeS2KNT1KOT2SQT4B" +
                "WT4BaT3SdT1KQU2BSU6SYU2BaU1SUV3K",
            brow = "QO1KbO1KRP1KaP1K",
            eye = "QQ1ERQ1WaQ1EbQ1WQR2EaR2E",
            smile = "UT2K",
            legLeft = "OU2KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "bU2KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "plate_tortoise.adult.engine",
            name = R.string.titan_form_plate_tortoise_adult_engine,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -2,
            faceDy = 2,
            swimLift = 1,
            shadowWidth = 17,
            head = "RD9KOE3KRE9DaE3KNF1KOFFDdF1KMG1KNG4DRG9WaG4DeG1KLH1KMH3DPHDWcH3DfH1KKI1KLI3DOI4WSI7DZI4WdI3DgI1K" +
                "JJ1KKJ3DNJ3WQJ5DVJ1WWJ5DbJ3WeJ3DhJ1KJK1KKK3DNK3WQK3DTK5WYK3DbK3WeK3DhK1KJL1KKL8DSL7BZL8DhL1KJM1K" +
                "KM6DQMBBbM6DhM1KJN1KKN4DON1MPNDBcN1DdN1MeN3DhN1KKO1KLO4DPO1MSO6BaO2BcO1MdO3DgO1KLP1KMP3DPP1MSP6B" +
                "aP2BcP1MdP2DfP1KMQ2KOQ1DPQ1BQQ1MRQABbQ1McQ1DdQ2KOR1KPR1SQR4BWR4BaR2ScR1KPS1KQS2SSS6BYS3SbS1KST7S" +
                "UU3K",
            brow = "",
            eye = "QO1ERO1WYO1EZO1WQP2EYP2E",
            smile = "UR2K",
            legLeft = "PT3KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZT3KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "plate_tortoise.adult.flow",
            name = R.string.titan_form_plate_tortoise_adult_flow,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = 0,
            faceDy = 3,
            swimLift = 2,
            shadowWidth = 21,
            head = "RF9KJG3KOG3KRG9DaG3KfG3KIH1KJH3MMH2KOHFDdH2KfH3MiH1KHI1KII4MMI4DQIBWbI4DfI4MjI1KHJ1KIJ4MMJ2DOJ6W" +
                "UJ3DXJ6WdJ2DfJ4MjJ1KIK1KJK3MMK1DNK4WRK9DaK4WeK1DfK3MiK1KIL1KJL3DML4WQL3DTL5WYL3DbL4WfL3DiL1KIM1K" +
                "JMADTM5BYMADiM1KIN1KJN7DQNBBbN7DiN1KIO1KJO6DPODBcO6DiO1KJP1KKP4DOP2BSP6BaP3BdP4DhP1KKQ1KLQ3DOQ2B" +
                "SQ6BaQ3BdQ3DgQ1KLR2KNR1DOR1SPR6BVR2MXR4BbR2SdR1DeR2KNS2KPS5BWS5BbS1ScS2KOT1KPT2SRT8BZT3ScT1KRU1B" +
                "SU6SYU1BZU1SUV3K",
            brow = "",
            eye = "QP1ERP1WYP1EZP1WQQ2EYQ2E",
            smile = "US2K",
            legLeft = "PU2KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "aU2KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "plate_tortoise.titan.power",
            name = R.string.titan_form_plate_tortoise_titan_power,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -6,
            faceDy = 3,
            swimLift = 2,
            shadowWidth = 24,
            head = "R98KQA1KRA8DZA1KRB3KUB2MWB3KTC1KUC2MWC1KQD4KUD2MWD5KNE3KQEBDbE3KKF3KNFHDeF3KJG1KKG7DRG9WaG7DhG1K" +
                "IH1KJH5DOHFWdH5DiH1KHI1KII4DMI5WRI9DaI5WfI4DjI1KGJ1KHJ4DLJ4WPJDDcJ4WgJ4DkJ1KGK1KHK3DKK4WOK5DTK5W" +
                "YK5DdK4WhK3DkK1KFL1KGLCDSL7BZLBDkL1KFM1KGM9DPMDBcM8DkM1KFN1KGN3DJN1MKN3DNN1BPNCBcN2BeN3DhN1MiN2D" +
                "kN1KGO2KIO1DJO1MKO2DMO3BQOABbO4BfO2DhO1MiO1DjO1KIP1KJP3DMP2BQPABcP3BfP3DiP1KJQ1KKQ1DLQ1SMQ2BQQAB" +
                "cQ2BeQ2SgQ1DhQ1KKR2KMRIBeR1SfR2KLS1KMS2SOS6BWS6BcS3SfS1KMT2KOT2SQTABaT3SdT2KQU1BRU8SZU1BaU1STV5K",
            brow = "ON1KbN1KPO1KaO1K",
            eye = "OP1EPP1WaP1EbP1WOQ2EaQ2E",
            smile = "US2K",
            legLeft = "MU4KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "bU4KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "plate_tortoise.titan.engine",
            name = R.string.titan_form_plate_tortoise_titan_engine,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -5,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 21,
            head = "RA9KOB3KRB9DaB3KMC2KOCFDdC2KLD1KMD6DSD7WZD6DfD1KKE1KLE4DPEDWcE4DgE1KJF1KKF4DOF5WTF5DYF5WdF4DhF1K" +
                "IG1KJG4DNG4WRG9DaG4WeG4DiG1KHH1KIH4DMH4WQH5DVH1WWH5DbH4WfH4DjH1KHI1KII4DMI3WPI4DTI5WYI4DcI3WfI4D" +
                "jI1KHJ1KIJADSJ7BZJADjJ1KHK1KIK8DQKBBbK8DjK1KHL1KIL4DML1MNL2DPLDBcL3DfL1MgL3DjL1KIM1KJM4DNM1WOMFB" +
                "dM1WeM4DiM1KJN1KKN3DNN1MON2BSN8BcN2BeN1MfN2DhN1KJO1KKO3DNO1MOO2BSO8BcO2BeO1MfO2DhO1KKP2KMP1DNP1S" +
                "OP1MPPDBcP1SdP1MeP1DfP2KMQ2KOQ6BWQ6BcQ1SdQ2KNR1KOR1SPRCBbR2SdR1KOS1KPS2SRS8BZS3ScS1KRT1BST6SYT1B" +
                "ZT1SUU3K",
            brow = "",
            eye = "QN1ERN1WaN1EbN1WQO2EaO2E",
            smile = "UQ2K",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "plate_tortoise.titan.flow",
            name = R.string.titan_form_plate_tortoise_titan_flow,
            palette = listOf(
                Color(0xFF7FA36B),
                Color(0xFF5E7F4E),
                Color(0xFFA3C48F),
                Color(0xFF3A3A3A),
                Color(0xFF6A6A6A),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -3,
            faceDy = 2,
            swimLift = 1,
            shadowWidth = 25,
            head = "QCBKND3KQDBDbD3KHE3KLE2KNEHDeE2KhE3KGF1KHF3MKF1KLF6DRF9WaF6DgF1KhF3MkF1KFG1KGG4MKG4DOGFWdG4DhG4M" +
                "lG1KGH1KHH3MKH3DNH5WSH7DZH5WeH3DhH3MkH1KHI1KII1MJI3DMI4WQIBDbI4WfI3DiI1MjI1KGJ1KHJ4DLJ4WPJ4DTJ5W" +
                "YJ4DcJ4WgJ4DkJ1KGK1KHK4DLK3WOK4DSK7WZK4DdK3WgK4DkK1KGL1KHL9DQLBBbL9DkL1KGM1KHM8DPMDBcM8DkM1KGN1K" +
                "HN6DNNHBeN6DkN1KHO1KIO4DMO1WNO3BSO8BcO2BeO1WfO4DjO1KIP1KJP4DNP3BSP8BcP2BeP4DiP1KJQ2KLQ2DNQGBdQ1S" +
                "eQ2DgQ2KLR2KNR1SOR6BVR2MXR5BcR2SeR2KNS1KOS1SPSCBbS2SdS1KOT1KPT2SRT8BZT3ScT1KRU1BSU6SYU1BZU1SUV3K",
            brow = "",
            eye = "QO1ERO1WaO1EbO1WQP2EaP2E",
            smile = "UR1K",
            legLeft = "OU3KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "aU3KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "box_frog.hatchling",
            name = R.string.titan_form_box_frog_hatchling,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 7,
            faceDy = 2,
            swimLift = 1,
            shadowWidth = 7,
            head = "QM4KXM4KPN1KQN3LTN1SUN1KWN1KXN3LaN1SbN1KOO1KPO1LSO1WTO1SUO3KXO1LaO1WbO1ScO1KOP1KPP1SSP1WTP1BUP4L" +
                "aP1WbP1ScP1KPQ1KQQABaQ1SbQ1KOR1KPR2LRR9BaR1SbR1KOS1KPS1LQSABaS1SbS1KOT1KPT1LQT1BRT8KZT1BaT1SbT1K" +
                "OU1KPU1SQUADaU1SbU1KPV1KQVADaV1SbV1KPW1KQW1SRW2BTW4SXW2BZW2SbW1KVX1K",
            brow = "",
            eye = "QO2EYO2EQP2EYP2E",
            smile = "",
            legLeft = "QX1KRX3DUX1KRY3K",
            legRight = "WX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "box_frog.juvenile",
            name = R.string.titan_form_box_frog_juvenile,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 3,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 10,
            head = "PI4KYI4KOJ1KPJ3LSJ1STJ1KXJ1KYJ3LbJ1ScJ1KNK1KOK1LPK1WSK1WTK5KYK2WcK1SdK1KNL1KOL1LPL1WSL1WTL5LYL2W" +
                "cL1SdL1KNM1KOM1LPMDBcM1SdM1KMN1KNN2LPNDBcN1SdN1KMO1KNO1LOOEBcO1SdO1KMP1KNP1LOPEBcP1SdP1KMQ1KNQ1L" +
                "OQEBcQ1SdQ1KMR1KNR1LOR2BQRAKaR2BcR1SdR1KMS1KNS1LOSEBcS1SdS1KMT1KNT1SOTEDcT1SdT1KNU1KOUEDcU1SdU1K" +
                "NV1KOV2SQV2BSV6SYV2BaV3SdV1KOW1KUW3KcW1K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "",
            legLeft = "PW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "XW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "box_frog.adult.power",
            name = R.string.titan_form_box_frog_adult_power,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = 0,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 18,
            head = "MF2KPF2KaF3KeF1KLG1KMG1LNG1WPG1LQG1SRG1KZG1KaG2LcG1WeG1SfG1KKH1KLH1LMH3WQH1WRH1SSH1KYH1KZH1LaH2W" +
                "dH2WfH1SgH1KJI1KKI1LLI3WQI1WRI1SSI7KZI1LaI2WeI2WgI1ShI1KJJ1KKJ1LLJ3WQJ1WRJ1BSJ8LaJ2WeJ2WgJ1ShJ1K" +
                "JK1KKK1LLK1BMK5WRK9BaK5WfK1BgK1ShK1KIL1KJL2LLL2BNL2WPLDBcL2WeL2BgL1ShL1KIM1KJM1LKMMBgM1ShM1KIN1K" +
                "JN1LKNMBgN1ShN1KIO1KJO1LKO1BLO1MMOJBfO1MgO1ShO1KIP1KJP1LKP1BLP1MMP2BOPEKcP3BfP1MgP1ShP1KIQ1KJQ1L" +
                "KQMBgQ1ShQ1KIR1KJR1LKRMBgR1ShR1KIS1KJS1SKSMDgS1ShS1KJT1KKTMDgT1ShT1KJU1KKU4SOU4BSU6SYU4BcU5ShU1K" +
                "KV3KUV3KeV3K",
            brow = "OF1KdF1KOG1KdG1KPH1KcH1K",
            eye = "OI1EPI1WcI1EdI1WOJ2EcJ2E",
            smile = "",
            legLeft = "NV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "XV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "box_frog.adult.engine",
            name = R.string.titan_form_box_frog_adult_engine,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -3,
            faceDy = -6,
            swimLift = 0,
            shadowWidth = 13,
            head = "PC2KaC2KND2KPD1LQD1SRD1KZD1KaD1LbD1ScD2KME1KNE1LOE3WRE1SSE1KYE1KZE1LaE3WdE1SeE1KMF1KNF5WSF1STF5K" +
                "YF1LZF5WeF1KMG1KNG1WQG2WSG1BTG6LZG1WcG2WeG1KLH1KMH2LQH1WRH9BcH1WdH1BeH1SfH1KLI1KMI1LNIHBeI1SfI1K" +
                "LJ1KMJ1LNJHBeJ1SfJ1KLK1KMK1LNKHBeK1SfK1KLL1KML1LNLHBeL1SfL1KLM1KMM1LNMHBeM1SfM1KLN1KMN1LNN1BON1M" +
                "PNCKbN2BdN1MeN1SfN1KLO1KMO1LNO2BPO1MQOCBcO1MdO1BeO1SfO1KLP1KMP1LNP2BPP1MQPCBcP1MdP1BeP1SfP1KLQ1K" +
                "MQ1LNQ3BQQ1MRQABbQ1McQ2BeQ1SfQ1KLR1KMR1LNRHDeR1SfR1KLS1KMS1SNSHDeS1SfS1KMT1KNT2SPT3BST6SYT3BbT3S" +
                "eT1KNU1KUU3KdU1K",
            brow = "",
            eye = "OG1EPG1WaG1EbG1WOH2EaH2E",
            smile = "",
            legLeft = "OU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "box_frog.adult.flow",
            name = R.string.titan_form_box_frog_adult_flow,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -1,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 22,
            head = "NE4KaE4KMF1KNF3LQF1SRF1KZF1KaF3LdF1SeF1KLG1KMG1LNG4WRG1SSG1KYG1KZG1LaG4WeG1SfG1KLH1KMH1LNH5WSH1S" +
                "TH5KYH1LZH5WeH1SfH1KLI1KMI1LNI1WQI2WSI1BTI6LZI1WcI2WeI1SfI1KKJ1KLJ2LNJ1WQJ1WRJ9BcJ2WeJ1BfJ1SgJ1K" +
                "KK1KLK1LMKJBfK1SgK1KKL1KLL1LMLJBfL1SgL1KKM1KLM1LMMJBfM1SgM1KKN1KLN1LMNJBfN1SgN1KKO1KLO1LMOJBfO1S" +
                "gO1KKP1KLP1LMP3BPPCKbP4BfP1SgP1KKQ1KLQ1LMQJBfQ1SgQ1KKR1KLR1LMR9BVR2MXR8BfR1SgR1KKS1KLS1LMSJDfS1S" +
                "gS2KIT2KKT2SMTJDfT3SiT2KHU1KIU2SKU2KMU3SPU3BSU6SYU3BbU4SfU3KiU2SkU1KIV2KMV2KUV3KdV2KiV2K",
            brow = "",
            eye = "OI1EPI1WaI1EbI1WOJ2EaJ2E",
            smile = "",
            legLeft = "OV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "box_frog.titan.power",
            name = R.string.titan_form_box_frog_titan_power,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -4,
            faceDy = -6,
            swimLift = 0,
            shadowWidth = 22,
            head = "LB4KcB4KKC1KLC3LOC1SPC2KaC2KcC3LfC1SgC1KJD1KKD1LLD4WPD1LQD1SRD1KZD1KaD2LcD4WgD1ShD1KIE1KJE1LKE2W" +
                "NE3WQE1SRE1KZE1KaE1LbE2WeE3WhE1SiE1KIF1KJF4WOF3WRF1SSF7KZF1LaF2WdF5WiF1KHG1KIG1LJG3WOG3WRG1BSG8L" +
                "aG2WeG4WiG1SjG1KHH1KIH1LJH1BKH2WOH2WQHBBbH1WeH3WhH1BiH1SjH1KGI1KHI2LJI2BLI4WPIDBcI4WgI2BiI1SjI1K" +
                "GJ1KHJ1LIJQBiJ1SjJ1KGK1KHK1LIKQBiK1SjK1KGL1KHL1LILQBiL1SjL1KGM1KHM1LIMQBiM1SjM1KGN1KHN1LIN1BJN1M" +
                "KNNBhN1MiN1SjN1KGO1KHO1LIO1BJO1MKO3BNOGKdO4BhO1MiO1SjO1KGP1KHP1LIPQBiP1SjP1KGQ1KHQ1LIQQBiQ1SjQ1K" +
                "GR1KHR1LIRQBiR1SjR1KGS1KHS1SISQDiS1SjS1KHT1KITQDiT1SjT1KHU1KIU4SMU5BRU8SZU5BeU5SjU1KIV3KTV5KgV3K",
            brow = "ME1KdE1KNF1KcF1K",
            eye = "MG1ENG1WcG1EdG1WMH2EcH2E",
            smile = "",
            legLeft = "LV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "YV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "box_frog.titan.engine",
            name = R.string.titan_form_box_frog_titan_engine,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -6,
            faceDy = -9,
            swimLift = 0,
            shadowWidth = 17,
            head = "M95Ka95KLA1KMA4LQA1SRA1KZA1KaA4LeA1SfA1KKB1KLB1LMB5WRB1SSB1KYB1KZB1LaB5WfB1SgB1KKC1KLC1LMC6WSC7K" +
                "ZC6WfC1SgC1KKD1KLD1LMD2WQD2WSD7LZD3WeD1WfD1SgD1KJE1KKE2LME2WQE1WRE9BaE2WeE1WfE1BgE1ShE1KJF1KKF1L" +
                "LFLBgF1ShF1KJG1KKG1LLGLBgG1ShG1KJH1KKH1LLHLBgH1ShH1KJI1KKI1LLILBgI1ShI1KJJ1KKJ1LLJLBgJ1ShJ1KJK1K" +
                "KK1LLKLBgK1ShK1KJL1KKL1LLL1BML1MNLIBfL1MgL1ShL1KJM1KKM1LLM3BOMEKcM4BgM1ShM1KJN1KKN1LLN2BNN1MONGB" +
                "eN1MfN1BgN1ShN1KJO1KKO1LLO2BNO1MOOGBeO1MfO1BgO1ShO1KJP1KKP1LLP3BOP1MPPEBdP1MeP2BgP1ShP1KJQ1KKQ1L" +
                "LQLBgQ1ShQ1KJR1KKR1LLRLDgR1ShR1KJS1KKS1SLSLDgS1ShS1KKT1KLT3SOT4BST6SYT4BcT4SgT1KLU2KUU3KeU2K",
            brow = "",
            eye = "OD1EPD1WcD1EdD1WOE2EcE2E",
            smile = "",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "box_frog.titan.flow",
            name = R.string.titan_form_box_frog_titan_flow,
            palette = listOf(
                Color(0xFF6DAA4F),
                Color(0xFF4F8436),
                Color(0xFF93CC73),
                Color(0xFFB5835A),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -5,
            faceDy = -7,
            swimLift = 0,
            shadowWidth = 24,
            head = "NA2KcA2KLB2KNB1LOB1SPB2KaB2KcB1LdB1SeB2KKC1KLC2LNC2WPC1LQC1SRC1KZC1KaC2LcC2WeC1LfC1SgC1KJD1KKD1L" +
                "LD6WRD1SSD1KYD1KZD1LaD6WgD1ShD1KJE1KKE1LLE6WRE1SSE7KZE1LaE6WgE1ShE1KJF1KKF1LLF1WOF3WRF1BSF8LaF2W" +
                "eF2WgF1ShF1KIG1KJG2LLG1WOG3WRG9BaG2WeG2WgG1BhG1SiG1KIH1KJH1LKH3BNH2WPHDBcH2WeH3BhH1SiH1KII1KJI1L" +
                "KINBhI1SiI1KIJ1KJJ1LKJNBhJ1SiJ1KIK1KJK1LKKNBhK1SiK1KIL1KJL1LKLNBhL1SiL1KIM1KJM1LKMNBhM1SiM1KIN1K" +
                "JN1LKNNBhN1SiN1KIO1KJO1LKO4BOOFKdO4BhO1SiO1KIP1KJP1LKPNBhP1SiP1KIQ1KJQ1LKQNBhQ1SiQ1KIR1KJR1LKRBB" +
                "VR2MXRABhR1SiR1KIS1KJS1LKSNDhS1SiS1KHT2KJT1SKTNDhT2SjT2KGU1KHU2SJU1KKU4SOU4BSU6SYU4BcU5ShU2KjU2S" +
                "lU1KHV2KKV3KUV3KeV3KjV2K",
            brow = "",
            eye = "MF1ENF1WcF1EdF1WMG2EcG2E",
            smile = "",
            legLeft = "NV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "sandbag_badger.hatchling",
            name = R.string.titan_form_sandbag_badger_hatchling,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFF9A9A9A),
            ),
            gearDy = 3,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 7,
            head = "SI1KYI1KRJ1KSJ1DTJ5KYJ1DZJ1KSK1KTK4DXK2KSL1KTL4DXL1KRM2KTM4DXM1SYM2KQN1KRN3LUN4BYN1LZN1SaN1KPO1K" +
                "QO1LRO3DUO2WWO3DZO1BaO1SbO1KPP1KQP1LRP3DUP2WWP3DZP1BaP1SbP1KPQ1KQQ1LRQ1DUQ2WYQ1DZQ1BaQ1SbQ1KOR1K" +
                "PR1SQR1LRR1DUR2WYR1DZR1BaR2ScR1KPS1KQS4BUS2WWS4BaS1SbS1KPT1KQT1LRT3BWT4BaT1SbT1KPU1KQU1SRU8BZU2S" +
                "bU1KQV1KRV8BZV1SaV1KTW4SXW1BVX1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "UT2K",
            legLeft = "QW1KRW2DQX1KRX3DUX1KRY3K",
            legRight = "YW2DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "sandbag_badger.juvenile",
            name = R.string.titan_form_sandbag_badger_juvenile,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFF9A9A9A),
            ),
            gearDy = -1,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 9,
            head = "SE1KYE1KRF1KSF1DTF5KYF1DZF1KSG1KTG4DXG2KSH1KTH4DXH1KRI2KTI4DXI1SYI2KPJ2KRJ3LUJ4BYJ1LZJ1SaJ2KOK1K" +
                "PK1LQK3DTK1BUK2WWK1BXK3DaK1LbK1ScK1KOL1KPL1LQL3DTL1BUL2WWL1BXL3DaL1BbL1ScL1KNM1KOM2LQM3DTM1BUM2W" +
                "WM1BXM3DaM2BcM1SdM1KNN1KON1LPN1BQN2DUN2WWN1BXN1DaN2BcN1SdN1KNO1KOO1LPO1BQO2DUO2WWO1BXO1DaO2BcO1S" +
                "dO1KNP1KOP1LPP5BUP2WWP6BcP1SdP1KNQ1KOQ1LPQ5BWQ6BcQ1SdQ1KNR1KOR1LPRDBcR1SdR1KNS1KOS1SPSCBbS2SdS1K" +
                "OT1KPTBBaT2ScT1KOU1KPU1SQUABaU1SbU1KSV6SYV1BUW3K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "UQ2K",
            legLeft = "PV1KQV2DPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZV2DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "sandbag_badger.adult.power",
            name = R.string.titan_form_sandbag_badger_adult_power,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFFE0533D),
            ),
            gearDy = -3,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 17,
            head = "SC1KYC1KRD1KSD1DTD5KYD1DZD1KSE1KTE4DXE2KRF2KTF4DXF3KOG3KRG2LTG4DXG2LZG1SaG3KNH1KOH4LSH8BaH2LcH1S" +
                "dH1KLI2KNI1LOI3DRI3BUI2WWI3BZI3DcI1BdI1SeI2KKJ1KLJ3LOJ3DRJ3BUJ2WWJ3BZJ3DcJ2BeJ1LfJ1SgJ1KKK1KLK1L" +
                "MK2BOK2DRK3BUK2WWK3BZK2DcK3BfK1SgK1KJL1KKL2LML2BOL3DSL2BUL2WWL3BZL1DbL1DcL4BgL1ShL1KJM1KKM1LLM3B" +
                "OM2DSM2BUM2WWM3BZM1DcM4BgM1ShM1KJN1KKN1LLN1MMN2BON2DSN2BUN2WWN3BZN1DcN3BfN1MgN1ShN1KJO1KKO1LLO1M" +
                "MO8BUO2WWO9BfO1MgO1ShO1KJP1KKP1LLP9BWPABgP1ShP1KJQ1KKQ1SLQKBfQ2ShQ1KKR1KLR1SMRIBeR2SgR1KLS1KMS1S" +
                "NSFBcS3SfS1KMT1KNT1SOTEBcT1SdT2KQU2BSU6SYU3BUV3K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "UP2K",
            legLeft = "NU1KOU2DNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "bU2DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "sandbag_badger.adult.engine",
            name = R.string.titan_form_sandbag_badger_adult_engine,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFF4C9BE8),
            ),
            gearDy = -5,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 13,
            head = "SA1KYA1KRB1KSB1DTB5KYB1DZB1KSC1KTC4DXC2KSD1KTD4DXD2KQE2KSE1LTE4DXE1LYE1SZE2KPF1KQF3LTF6BZF1LaF1S" +
                "bF1KOG1KPG3DSG2BUG2WWG2BYG3DbG1ScG1KNH1KOH1LPH3DSH2BUH2WWH2BYH3DbH1BcH1SdH1KMI1KNI2LPI3DSI2BUI2W" +
                "WI2BYI3DbI2BdI1SeI1KMJ1KNJ1LOJ1BPJ3DSJ2BUJ2WWJ2BYJ3DbJ2BdJ1SeJ1KLK1KMK2LOK1BPK3DSK2BUK2WWK2BYK3D" +
                "bK3BeK1SfK1KLL1KML2MOL1BPL1DSL2BUL2WWL2BaL1DbL2BdL2MfL1KLM1KMM2MOM1BPM1DSM2BUM2WWM2BaM1DbM2BdM2M" +
                "fM1KLN1KMN3MPN5BUN2WWN7BdN2MfN1KLO1KMO2MOO1BPO1MQO4BWO6BcO3MfO1KLP1KMP2MOP1BPP1MQPCBcP3MfP1KLQ1K" +
                "MQ2MOQ2BQQ1MRQABbQ1McQ1BdQ2MfQ1KLR1KMR2MOREBcR1SdR2MfR1KMS2KOSDBbS2SdS2KNT1KOT1SPTCBbT1ScT1KRU1B" +
                "SU2SUU2BWU2SYU2BUV3SUW3K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "UO2K",
            legLeft = "OU1KPU2DOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "aU2DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "sandbag_badger.adult.flow",
            name = R.string.titan_form_sandbag_badger_adult_flow,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFF3FBF8F),
            ),
            gearDy = -4,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 15,
            head = "SB1KYB1KRC1KSC1DTC5KYC1DZC1KSD1KTD4DXD2KSE1KTE4DXE2KPF3KSF1LTF4DXF1LYF1SZF3KOG1KPG4LTG6BZG2LbG1S" +
                "cG1KNH1KOH1LPH3DSH2BUH2WWH2BYH3DbH1BcH1SdH1KMI1KNI2LPI3DSI2BUI2WWI2BYI3DbI2BdI1SeI1KLJ1KMJ2LOJ1B" +
                "PJ3DSJ2BUJ2WWJ2BYJ3DbJ3BeJ1SfJ1KLK1KMK1LNK2BPK3DSK2BUK2WWK2BYK3DbK3BeK1SfK1KKL1KLL2LNL2BPL1DSL2B" +
                "UL2WWL2BaL1DbL4BfL1SgL1KKM1KLM1LMM3BPM1DSM2BUM2WWM2BaM1DbM4BfM1SgM1KKN1KLN1LMN8BUN2WWN9BfN1SgN1K" +
                "KO1KLO1LMO8BWO9BfO1SgO1KKP1KLP1SMPIBeP2SgP1KLQ1KMQ1SNQ8BVQ2MXQ6BdQ2SfQ1KMR1KNRGBdR1SeR1KMS1KNS1S" +
                "OSDBbS3SeS1KNT1KOT1SPTCBbT1ScT2KQU2BSU6SYU3BUV1KVV1SWV1KVW1K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "UO2K",
            legLeft = "OU1KPU1DOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "bU1DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "sandbag_badger.titan.power",
            name = R.string.titan_form_sandbag_badger_titan_power,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFFE0533D),
            ),
            gearDy = -6,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 21,
            head = "S91KY91KRA1KSA1DTA5KYA1DZA1KSB1KTB4DXB2KRC2KTC4DXC3KOD3KRD2LTD4DXD2LZD1SaD3KME2KOE4LSE8BaE2LcE1S" +
                "dE2KLF1KMF1LNF3DQF4BUF2WWF4BaF3DdF1LeF1SfF1KKG1KLG2LNG3DQG4BUG2WWG4BaG3DdG2BfG1SgG1KJH1KKH2LMH1B" +
                "NH3DQH4BUH2WWH4BaH3DdH3BgH1ShH1KII1KJI2LLI2BNI1DPI1DQI4BUI2WWI4BaI1DcI1DdI4BhI1SiI1KHJ1KIJ2LKJ3B" +
                "NJ2DQJ4BUJ2WWJ4BbJ2DdJ5BiJ1SjJ1KHK1KIK1LJK4BNK1DQK4BUK2WWK4BcK1DdK5BiK1SjK1KHL1KIL1LJL4BNL1DQL4B" +
                "UL2WWL4BcL1DdL5BiL1SjL1KHM1KIM1LJM1MKMABUM2WWMBBhM1MiM1SjM1KHN1KIN1LJN1MKNABWNBBhN1MiN1SjN1KHO1K" +
                "IO1LJOPBiO1SjO1KHP1KIP1SJPOBhP2SjP1KIQ1KJQ1SKQMBgQ2SiQ1KJR1KKR1SLRKBfR2ShR1KKS1KLSJBeS2SgS1KKT1K" +
                "LT1SMTIBeT1SfT1KPU2BRU2STU4BXU2SZU3BTV5STW5K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "UN2K",
            legLeft = "LU1KMU3DLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "cU3DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "sandbag_badger.titan.engine",
            name = R.string.titan_form_sandbag_badger_titan_engine,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFF4C9BE8),
            ),
            gearDy = -8,
            faceDy = -3,
            swimLift = 0,
            shadowWidth = 17,
            head = "S71KY71KR81KS81DT85KY81DZ81KS91KT94DX92KSA1KTA4DXA2KQB2KSB1LTB4DXB1LYB1SZB2KOC2KQC3LTC6BZC1LaC1S" +
                "bC2KND1KOD3DRD3BUD2WWD3BZD3DcD1SdD1KME1KNE1LOE3DRE3BUE2WWE3BZE3DcE1BdE1SeE1KLF1KMF2LOF3DRF3BUF2W" +
                "WF3BZF3DcF2BeF1SfF1KKG1KLG2LNG1BOG3DRG3BUG2WWG3BZG3DcG3BfG1SgG1KKH1KLH1LMH2BOH3DRH3BUH2WWH3BZH3D" +
                "cH3BfH1SgH1KJI1KKI2LMI2BOI3DRI3BUI2WWI3BZI3DcI4BgI1ShI1KJJ1KKJ2MMJ2BOJ2DSJ2BUJ2WWJ3BZJ1DcJ3BfJ2M" +
                "hJ1KJK1KKK2MMK2BOK2DSK2BUK2WWK3BZK1DcK3BfK2MhK1KJL1KKL3MNL7BUL2WWL9BfL2MhL1KJM1KKM2MMM8BWM9BfM2M" +
                "hM1KJN1KKN2MMN1BNN1MONGBeN3MhN1KJO1KKO2MMO1BNO1MOOGBeO3MhO1KJP1KKP2MMP2BOP1MPPEBdP1MeP1BfP2MhP1K" +
                "JQ1KKQ2MMQJBfQ2MhQ1KJR1KKR2MMR1SNRGBdR2SfR2MhR1KKS3KNSFBcS2SeS3KMT1KNT1SOTEBcT1SdT1KQUBBSV6SYV1B" +
                "UW3K",
            brow = "",
            eye = "QJ1ERJ1WaJ1EbJ1WQK2EaK2E",
            smile = "UM2K",
            legLeft = "NU1KOU2DNV1KOV4DNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "bU2DdU1KZV4DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "sandbag_badger.titan.flow",
            name = R.string.titan_form_sandbag_badger_titan_flow,
            palette = listOf(
                Color(0xFFB8A27A),
                Color(0xFF8C7853),
                Color(0xFFD6C39C),
                Color(0xFF34302C),
                Color(0xFFF4F1E4),
                Color(0xFFF4F1E4),
                Color(0xFF3FBF8F),
            ),
            gearDy = -7,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 19,
            head = "S81KY81KR91KS91DT95KY91DZ91KSA1KTA4DXA2KSB1KTB4DXB2KPC3KSC1LTC4DXC1LYC1SZC3KND2KPD4LTD6BZD2LbD1S" +
                "cD2KME1KNE1LOE3DRE3BUE2WWE3BZE3DcE1LdE1SeE1KLF1KMF2LOF3DRF3BUF2WWF3BZF3DcF2BeF1SfF1KKG1KLG2LNG1B" +
                "OG3DRG3BUG2WWG3BZG3DcG3BfG1SgG1KJH1KKH2LMH2BOH3DRH3BUH2WWH3BZH3DcH4BgH1ShH1KJI1KKI1LLI3BOI3DRI3B" +
                "UI2WWI3BZI3DcI4BgI1ShI1KIJ1KJJ2LLJ3BOJ3DRJ3BUJ2WWJ3BZJ3DcJ5BhJ1SiJ1KIK1KJK1LKK4BOK2DSK2BUK2WWK3B" +
                "ZK1DcK5BhK1SiK1KIL1KJL1LKL4BOL2DSL2BUL2WWL3BZL1DcL5BhL1SiL1KIM1KJM1LKMABUM2WWMBBhM1SiM1KIN1KJN1L" +
                "KNABWNBBhN1SiN1KIO1KJO1SKOMBgO2SiO1KJP1KKPMBgP1ShP1KJQ1KKQ1SLQABVQ2MXQ8BfQ2ShQ1KKR1KLR1SMRIBeR2S" +
                "gR1KLS1KMS1SNSGBdS2SfS1KMT1KNT1SOTEBcT2SeT1KPUDBSV6SYV1BUW3K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "UN2K",
            legLeft = "NU1KOU1DNV1KOV4DNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "cU1DdU1KZV4DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "kettle_ram.hatchling",
            name = R.string.titan_form_kettle_ram_hatchling,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFF9A9A9A),
            ),
            gearDy = 4,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 9,
            head = "UJ3KSK2KUK3WXK2KRL1KSL7WZL1KPM2KRM3WUM3BXM3WaM2KON1KPN4WTN5BYN4WcN1KNO1KOO4WSO7BZO4WdO1KNP1KOP4W" +
                "SP7BZP4WdP1KOQ1KPQ2WRQ1BUQ2BYQ2BaQ2WcQ1KOR1KPR1SQR2BUR1BVR1LYR2BaR2ScR1KPS1KQS4BUS3LXS3BaS1SbS1K" +
                "PT1KQT1LRT3BWT1LXT3BaT1SbT1KPU1KQU1SRU8BZU2SbU1KQV1KRV8BZV1SaV1KTW4SXW1BVX1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "UT2K",
            legLeft = "QW1KRW2DQX1KRX3DUX1KRY3K",
            legRight = "YW2DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "kettle_ram.juvenile",
            name = R.string.titan_form_kettle_ram_juvenile,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFF9A9A9A),
            ),
            gearDy = -1,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 13,
            head = "TE5KRF2KTF5WYF2KQG1KRG9WaG1KPH1KQH3WTH5KYH3WbH1KOI1KPI3WSI1KTI4LXI1SYI1KZI3WcI1KMJ3KPJ2WRJ1BSJ2L" +
                "UJ4BYJ2LaJ2WcJ3KLK1KMK5WRK9BaK5WfK1KLL1KML5WRL9BaL5WfL1KLM1KMM5WRM9BaM5WfM1KMN1KNN3WQN2BUN4BaN1B" +
                "bN3WeN1KNO1KOO4BUO4BaO2BcO1SdO1KNP1KOP1LPP5BUP3LXP5BcP1SdP1KNQ1KOQ1LPQ4BTQ1LWQ2LYQ4BcQ1SdQ1KNR1K" +
                "OR1LPR4BTR5LYR4BcR1SdR1KNS1KOS1SPS5BUS3LXS4BbS2SdS1KOT1KPTBBaT2ScT1KOU1KPU1SQUABaU1SbU1KSV6SYV1B" +
                "UW3K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "UQ2K",
            legLeft = "PV1KQV2DPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZV2DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "kettle_ram.adult.power",
            name = R.string.titan_form_kettle_ram_adult_power,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFFE0533D),
            ),
            gearDy = -5,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 21,
            head = "SA7KPB3KSB7WZB3KOC1KPCDWcC1KND1KOD4WSD7KZD4WdD1KME1KNE3WQE2KZE2KbE3WeE1KLF1KMF3WPF1KRF9KbF1KcF3W" +
                "fF1KLG1KMG2WOG3KRG8LZG1SaG3KdG2WfG1KJH3KMH2WOH4LSH8BaH3LdH2WfH3KII1KJI5WOIFBdI5WiI1KHJ1KIJ5WNJHB" +
                "eJ5WjJ1KHK1KIK5WNK3BRKABcK2BeK5WjK1KHL1KIL5WNL4BSL8BbL3BeL5WjL1KIM1KJM3WMM4BSM8BcM3BfM3WiM1KJN1K" +
                "KN1BLN1MMN4BSN8BcN3BfN1MgN1ShN1KJO1KKO1LLO1MMO6BSO7LZO6BfO1MgO1ShO1KJP1KKP1LLP6BRP3LWP4LaP6BgP1S" +
                "hP1KJQ1KKQ1SLQ7BSQ7LZQ6BfQ2ShQ1KKR1KLR1SMR8BUR3LXR7BeR2SgR1KLS1KMS1SNSFBcS3SfS1KMT1KNT1SOTEBcT1S" +
                "dT2KQU2BSU6SYU3BUV3K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "UP2K",
            legLeft = "NU1KOU2DNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "bU2DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "kettle_ram.adult.engine",
            name = R.string.titan_form_kettle_ram_adult_engine,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFF4C9BE8),
            ),
            gearDy = -7,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 17,
            head = "U83KR93KU93WX93KPA2KRA9WaA2KOB1KPB5WUB3KXB5WcB1KNC1KOC3WRC9KaC3WdC1KND1KOD2WQD2KSD6LYD1SZD2KbD2W" +
                "dD1KME2KOE2WQE3LTE6BZE2LbE2WdE2KLF1KMF4WQFBBbF4WfF1KKG1KLG4WPGDBcG4WgG1KJH1KKH6WQHBBbH6WhH1KJI1K" +
                "KI6WQIBBbI6WhI1KKJ1KLJ4WPJDBcJ4WgJ1KLK1KMK4BSK6BaK4BeK1SfK1KLL1KML1LNL3BSL6BaL4BeL1SfL1KLM1KMM1L" +
                "NM1BOM1MPM4BTM5LYM5BdM1MeM1SfM1KLN1KMN1LNN2BPN1MQN2BSN2LWN3LZN3BcN1MdN1BeN1SfN1KLO1KMO1SNO2BPO1M" +
                "QO2BSO7LZO3BcO1MdO2SfO1KMP1KNP3BQP1MRP2BTP5LYP3BbP1McP1BdP1SeP1KMQ1KNQ1SOQEBcQ2SeQ1KNR1KORDBbR2S" +
                "dR1KNS1KOS1SPSCBbS1ScS1KRT1BST2SUT2BWT2SYT2BUU3SUV3K",
            brow = "",
            eye = "QK1ERK1WYK1EZK1WQL2EYL2E",
            smile = "UN2K",
            legLeft = "OT1KPT2DOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "aT2DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "kettle_ram.adult.flow",
            name = R.string.titan_form_kettle_ram_adult_flow,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFF3FBF8F),
            ),
            gearDy = -5,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 19,
            head = "SA7KQB2KSB7WZB2KPC1KQCBWbC1KOD1KPD3WSD7KZD3WcD1KNE1KOE2WQEBKbE2WdE1KMF1KNF3WQF2KSF6LYF1SZF2KbF3W" +
                "eF1KKG3KNG2WPG1BQG3LTG6BZG3LcG2WeG3KJH1KKH5WPHDBcH5WhH1KJI1KKI5WPIDBcI5WhI1KIJ1KJJ2WLJ2MNJ2WPJDB" +
                "cJ2WeJ2MgJ2WiJ1KJK1KKK5WPKDBcK5WhK1KJL1KKL4WOL2BSL6BaL3BdL4WhL1KKM1KLM5BSM6BaM5BfM1SgM1KKN1KLN1L" +
                "MN8BUN3LXN8BfN1SgN1KKO1KLO1LMO6BSO2LWO3LZO6BfO1SgO1KKP1KLP1SMP6BSP7LZP5BeP2SgP1KLQ1KMQ1SNQ6BTQ2L" +
                "VQ2MXQ1LYQ5BdQ2SfQ1KMR1KNRGBdR1SeR1KMS1KNS1SOSDBbS3SeS1KNT1KOT1SPTCBbT1ScT2KQU2BSU6SYU3BUV1KVV1S" +
                "WV1KVW1K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "UO2K",
            legLeft = "OU1KPU1DOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "bU1DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "kettle_ram.titan.power",
            name = R.string.titan_form_kettle_ram_titan_power,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFFE0533D),
            ),
            gearDy = -9,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 25,
            head = "S67KP73KS77WZ73KN82KP8DWc82KM91KN95WS97KZ95We91KLA1KMA3WPA3KZA3KcA3WfA1KKB1KLB3WOB1KcB1KdB3WgB1K" +
                "KC1KLC2WNC1KRC9KdC1KeC2WgC1KJD1KKD3WND4KRD8LZD1SaD4KeD3WhD1KHE3KKE2WME2KOE4LSE8BaE2LcE1SdE2KfE2W" +
                "hE3KGF1KHF3WKF1KLF1WMF3LPFEBdF2LfF5WkF1KFG1KGG5WLG1LMGKBgG5WlG1KFH1KGH6WMHJBfH6WlH1KFI1KGI6WMI2B" +
                "PICBcI3BfI6WlI1KFJ1KGJ6WMJ3BQJABbJ4BfJ6WlJ1KGK1KHK4WLK3BQKABcK4BgK4WkK1KHL1KIL6BQLABcL6BiL1SjL1K" +
                "HM1KIM1LJM1MKMABUM3LXMABhM1MiM1SjM1KHN1KIN1LJN1MKN7BRN3LWN4LaN7BhN1MiN1SjN1KHO1KIO1LJO8BRO9LaO8B" +
                "iO1SjO1KHP1KIP1SJP8BRP9LaP7BhP2SjP1KIQ1KJQ1SKQ8BSQ7LZQ7BgQ2SiQ1KJR1KKR1SLRKBfR2ShR1KKS1KLSJBeS2S" +
                "gS1KKT1KLT1SMTIBeT1SfT1KPU2BRU2STU4BXU2SZU3BTV5STW5K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "UN2K",
            legLeft = "LU1KMU3DLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "cU3DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "kettle_ram.titan.engine",
            name = R.string.titan_form_kettle_ram_titan_engine,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFF4C9BE8),
            ),
            gearDy = -11,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 21,
            head = "T45KQ53KT55WY53KP61KQ6BWb61KO71KP75WU73KX75Wc71KN81KO83WR83KX83Ka83Wd81KM91KN92WP92KS97Ka92Kc92W" +
                "e91KLA1KMA3WPA3KSA6LYA1SZA3KcA3WfA1KLB1KMB2WOB2KQB3LTB6BZB1LaB1SbB2KdB2WfB1KJC3KMC2WOC3LRCABbC2L" +
                "dC2WfC3KID1KJD4WNDHBeD4WiD1KHE1KIE6WOEFBdE6WjE1KHF1KIF6WOFFBdF6WjF1KHG1KIG6WOGFBdG6WjG1KIH1KJH5W" +
                "OHFBdH5WiH1KJI1KKI2WMI4BSI8BcI3BfI2WhI1KJJ1KKJ1LLJ5BSJ8BcJ4BgJ1ShJ1KJK1KKK1LLK1BMK1MNKIBfK1MgK1S" +
                "hK1KJL1KKL1LLL8BTL1LWL2LYL8BgL1ShL1KJM1KKM1SLM2BNM1MOM4BSM7LZM5BeM1MfM2ShM1KKN1KLN2BNN1MON4BSN7L" +
                "ZN5BeN1MfN1SgN1KKO1KLO1LMO2BOO1MPO3BSO7LZO4BdO1MeO1BfO1SgO1KKP1KLP1SMP8BUP3LXP7BeP2SgP1KLQ1KMQ1S" +
                "NQGBdQ2SfQ1KMR1KNRFBcR2SeR1KMS1KNS1SOSEBcS1SdS1KQTBBSU6SYU1BUV3K",
            brow = "",
            eye = "QI1ERI1WaI1EbI1WQJ2EaJ2E",
            smile = "UL2K",
            legLeft = "NT1KOT2DNU1KOU4DNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "bT2DdT1KZU4DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "kettle_ram.titan.flow",
            name = R.string.titan_form_kettle_ram_titan_flow,
            palette = listOf(
                Color(0xFF3A3C42),
                Color(0xFF24262B),
                Color(0xFF5C5F68),
                Color(0xFF24262B),
                Color(0xFFE8E1D3),
                Color(0xFFF4F1E4),
                Color(0xFF3FBF8F),
            ),
            gearDy = -9,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 23,
            head = "R69KP72KR79Wa72KO81KP8DWc81KN91KO94WS97KZ94Wd91KMA1KNA3WQA2KZA2KbA3WeA1KLB1KMB2WOB2KSB7KbB2KdB2W" +
                "fB1KLC1KMC2WOC4KSC6LYC1SZC4KdC2WfC1KJD3KMD1WND2KPD4LTD6BZD2LbD1ScD2KeD1WfD3KIE1KJE2WLE1KME1WNE3L" +
                "QECBcE2LeE4WiE1KHF1KIF5WNFHBeF5WjF1KGG1KHG3WKG1MLG2WNGHBeG2WgG1MhG3WkG1KGH1KHH2WJH2MLH2WNHHBeH2W" +
                "gH2MiH2WkH1KGI1KHI6WNIHBeI6WkI1KHJ1KIJ4WMJJBfJ4WjJ1KIK1KJK7BSK8BcK5BhK1SiK1KIL1KJL1LKL6BSL8BcL5B" +
                "hL1SiL1KIM1KJM1LKM9BTM5LYM9BhM1SiM1KIN1KJN1LKN8BSN2LWN3LZN8BhN1SiN1KIO1KJO1SKO7BRO9LaO6BgO2SiO1K" +
                "JP1KKP8BSP7LZP7BgP1ShP1KJQ1KKQ1SLQ8BTQ2LVQ2MXQ1LYQ7BfQ2ShQ1KKR1KLR1SMRIBeR2SgR1KLS1KMS1SNSGBdS2S" +
                "fS1KMT1KNT1SOTEBcT2SeT1KPUDBSV6SYV1BUW3K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "UN2K",
            legLeft = "NU1KOU1DNV1KOV4DNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "cU1DdU1KZV4DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "sled_ox.hatchling",
            name = R.string.titan_form_sled_ox_hatchling,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 4,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 12,
            head = "NJ1KeJ1KMK1KNK1WOK1KdK1KeK1WfK1KNL1KOL1WPLCKcL1KdL1WeL1KNM1KOM1WPM1KQMALaM1SbM2KdM1WeM1KNN1KON2W" +
                "QN1LRN9BaN1SbN1KcN2WeN1KNO1KOO1WPOCBbO3WeO1KOP1KPPBBaP1SbP1WcP2KOQ1KPQ1LQQ2BUQ2BYQ2BaQ1SbQ1KOR1K" +
                "PR1LQR2BUR2WYR2BaR1SbR1KOS1KPS1LQS3BTS5WYS2BaS1SbS1KOT1KPT4DTT1WUT1KVT2WXT1KYT3DbT1KOU1KPUCDbU1K" +
                "PV1KQV1SRV2BTV4SXV2BZV2SbV1KVW1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "",
            legLeft = "QW1KRW3DUW1KQX1KRX3DUX1KRY3K",
            legRight = "WW1KXW3DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "sled_ox.juvenile",
            name = R.string.titan_form_sled_ox_juvenile,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 0,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 16,
            head = "LF1KgF1KKG1KLG1WMG1KfG1KgG1WhG1KKH1KLH1WMH1KOHFKfH1KgH1WhH1KKI1KLI1WMI2KOIELcI1SdI3KgI1WhI1KLJ1K" +
                "MJ2WOJ1LPJDBcJ1SdJ1KeJ2WgJ1KLK1KMK1WNKFBcK1SdK3WgK1KML1KNLFBcL1SdL3KMM1KNM1LOMEBcM1SdM1KMN1KNN1L" +
                "ON4BUN4BaN2BcN1SdN1KMO1KNO1LOO4BUO4BaO2BcO1SdO1KMP1KNP1LOP5BTP5WYP4BcP1SdP1KMQ1KNQ1LOQ4BSQ2WUQ1K" +
                "VQ2WXQ1KYQ1WZQ3BcQ1SdQ1KMR1KNR6DTR5WYR5DdR1KMS1KNS7DUS3WXS6DdS1KNT1KOTEBcT1SdT1KNU1KOU2SQU2BSU6S" +
                "YU2BaU3SdU1KOV1KUV3KcV1K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "",
            legLeft = "PV1KQV3DTV1KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "XV1KYV3DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "sled_ox.adult.power",
            name = R.string.titan_form_sled_ox_adult_power,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -2,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 24,
            head = "HD1KkD1KGE1KHE1WIE1KjE1KkE1WlE1KGF1KHF1WIF1KMFJKjF1KkF1WlF1KHG1KIG1WJG3KMGILeG1SfG4KjG1WkG1KHH1K" +
                "IH2WKH3LNHIBfH2LhH3WkH1KHI1KII2WKIMBgI1ShI3WkI1KIJ2KKJMBgJ1ShJ3KIK1KJK2LLK5BRKABcK4BgK1ShK1KIL1K" +
                "JL1LKL7BSL8BbL5BgL1ShL1KIM1KJM1LKM6BSM8BcM4BgM1ShM1KIN1KJN1LKN1BLN1MMN4BSN1BTN5WYN2BcN3BfN1MgN1S" +
                "hN1KIO1KJO1LKO1BLO1MMO5BRO3WUO1KVO2WXO1KYO2WaO5BfO1MgO1ShO1KIP1KJP1LKP7BRP9WaP6BgP1ShP1KIQ1KJQ8D" +
                "RQ9WaQ7DhQ1KIR1KJRBDUR3WXRADhR1KJS1KKS2SMSIBeS3ShS1KKT2KMT2SOT4BST6SYT4BcT3SfT2KMU1KUU3KeU1K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "sled_ox.adult.engine",
            name = R.string.titan_form_sled_ox_adult_engine,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -5,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 22,
            head = "IA1KjA1KHB1KIB1WJB1KiB1KjB1WkB1KIC1KJC1WKC1KNCHKhC1KiC1WjC1KID1KJD1WKD3KNDGLdD1SeD4KiD1WjD1KIE1K" +
                "JE1WKE1KLE1WME2LOEGBeE1LfE2WhE1KiE1WjE1KIF1KJF1WKF1KLF1WMFIBeF1SfF2WhF1KiF1WjF1KJG1KLG1KMGIBeG1S" +
                "fG2KiG1KLH1KMH1LNHHBeH1SfH1KLI1KMI1LNIHBeI1SfI1KLJ1KMJ1LNJHBeJ1SfJ1KLK1KMK1LNK3BSK6BaK4BeK1SfK1K" +
                "LL1KML1LNL3BSL2BUL3WXL1BaL4BeL1SfL1KLM1KMM1LNM1BOM1MPM3BSM2WUM1KVM2WXM1KYM1WZM4BdM1MeM1SfM1KLN1K" +
                "MN1LNN2BPN1MQN2BSN7WZN3BcN1MdN1BeN1SfN1KLO1KMO3DPO1MQO2DSO7WZO3DcO1MdO2DfO1KLP1KMP4DQP1MRP2DTP5W" +
                "YP3DbP1McP3DfP1KLQ1KMQ1LNQHBeQ1SfQ1KLR1KMR1SNRGBdR2SfR1KMS1KNS2SPS3BSS6SYS3BbS3SeS1KNT1KUT3KdT1K",
            brow = "",
            eye = "QK1ERK1WYK1EZK1WQL2EYL2E",
            smile = "",
            legLeft = "OT1KPT4DTT1KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XT1KYT4DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "sled_ox.adult.flow",
            name = R.string.titan_form_sled_ox_adult_flow,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -3,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 22,
            head = "IC1KjC1KHD1KID1WJD1KiD1KjD1WkD1KHE1KIE1WJE1KMEJKiE1KjE1WkE1KHF1KIF1WJF3KMFILeF1SfF4KjF1WkF1KIG1K" +
                "JG2WLG2LNGIBfG1LgG3WjG1KIH1KJH2WLHKBfH1SgH3WjH1KJI2KLIKBfI1SgI3KKJ1KLJ1LMJJBfJ1SgJ1KKK1KLK1LMKJB" +
                "fK1SgK1KKL1KLL1LML4BSL6BaL5BfL1SgL1KKM1KLM1LMM4BSM6BaM5BfM1SgM1KKN1KLN1LMN6BSN7WZN6BfN1SgN1KKO1K" +
                "LO1LMO5BRO3WUO1KVO2WXO1KYO2WaO5BfO1SgO1KKP1KLP6DRP9WaP6DgP1KKQ1KLQ7DSQ3WVQ2MXQ2WZQ7DgQ1KKR1KLR1L" +
                "MRJBfR1SgR1KKS1KLS1SMSIBeS2SgS1KLT1KMT3SPT3BST6SYT3BbT4SfT1KMU2KUU3KdU2K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "",
            legLeft = "OU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "sled_ox.titan.power",
            name = R.string.titan_form_sled_ox_titan_power,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -5,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 24,
            head = "HA1KkA1KGB1KHB1WIB1KjB1KkB1WlB1KGC1KHC1WIC1KKCNKjC1KkC1WlC1KHD1KID1WJD1KKDMLgD1ShD2KjD1WkD1KHE1K" +
                "IE3LLEMBhE2LjE1WkE1KHF1KIF1LJFPBiF1SjF1WkF1KHG1KIG1LJGPBiG1SjG1KGH1KHH2LJHPBiH1SjH1KGI1KHI1LII6B" +
                "PICBcI6BiI1SjI1KGJ1KHJ1LIJ7BQJABbJ7BiJ1SjJ1KGK1KHK1LIK6BQKABcK6BiK1SjK1KGL1KHL1LIL6BQLABcL6BiL1S" +
                "jL1KGM1KHM1LIM1BJM1MKM8BSM7WZM8BhM1MiM1SjM1KGN1KHN1LIN1BJN1MKN6BQN4WUN1KVN2WXN1KYN3WbN6BhN1MiN1S" +
                "jN1KGO1KHO1LIO8BQOBWbO7BiO1SjO1KGP1KHP9DQPBWbP8DjP1KGQ1KHQBDSQ7WZQADjQ1KHR1KIRQBiR1SjR1KHS1KIS2S" +
                "KSMBgS3SjS1KIT2KKT2SMT5BRT8SZT5BeT3ShT2KKU1KTU5KgU1K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "",
            legLeft = "LU1KMU6DSU1KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "YU1KZU6DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "sled_ox.titan.engine",
            name = R.string.titan_form_sled_ox_titan_engine,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -8,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 24,
            head = "H71Kk71KG81KH81WI81Kj81Kk81Wl81KG91KH91WI91KL9LKj91Kk91Wl91KHA1KIA1WJA2KLAKLfA1SgA3KjA1WkA1KHB1K" +
                "IB2WKB2LMBKBgB1LhB3WkB1KHC1KIC2WKCMBgC1ShC3WkC1KID2KKDMBgD1ShD3KJE1KKE1LLELBgE1ShE1KJF1KKF1LLFLB" +
                "gF1ShF1KJG1KKG1LLGLBgG1ShG1KJH1KKH1LLHLBgH1ShH1KJI1KKI1LLI5BSI8BcI4BgI1ShI1KJJ1KKJ1LLJ5BSJ8BcJ4B" +
                "gJ1ShJ1KJK1KKK1LLK1BMK1MNK6BTK1WUK1KVK2WXK1KYK7BfK1MgK1ShK1KJL1KKL1LLL6BRL9WaL6BgL1ShL1KJM1KKM1L" +
                "LM2BNM1MOM3BRM9WaM4BeM1MfM1BgM1ShM1KJN1KKN3DNN1MON3DRN9WaN4DeN1MfN2DhN1KJO1KKO4DOO1MPO3DSO7WZO4D" +
                "dO1MeO3DhO1KJP1KKP1LLP9BUP3WXP9BgP1ShP1KJQ1KKQ1LLQLBgQ1ShQ1KJR1KKR1SLRKBfR2ShR1KKS1KLS3SOS4BSS6S" +
                "YS4BcS4SgS1KLT2KUT3KeT2K",
            brow = "",
            eye = "QI1ERI1WaI1EbI1WQJ2EaJ2E",
            smile = "",
            legLeft = "NT1KOT5DTT1KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XT1KYT5DdT1KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "sled_ox.titan.flow",
            name = R.string.titan_form_sled_ox_titan_flow,
            palette = listOf(
                Color(0xFF8A5A3C),
                Color(0xFF66412A),
                Color(0xFFAD7B58),
                Color(0xFF3B2A20),
                Color(0xFFE8DCC2),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -6,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 24,
            head = "H91Kk91KGA1KHA1WIA1KjA1KkA1WlA1KGB1KHB1WIB1KLBLKjB1KkB1WlB1KHC1KIC1WJC2KLCKLfC1SgC3KjC1WkC1KHD1K" +
                "ID2WKD2LMDKBgD1LhD3WkD1KHE1KIE1WJEOBhE1SiE2WkE1KIF1KJFOBhF1SiF2KIG1KJG1LKGNBhG1SiG1KIH1KJH1LKHNB" +
                "hH1SiH1KII1KJI1LKINBhI1SiI1KIJ1KJJ1LKJNBhJ1SiJ1KIK1KJK1LKK6BSK8BcK5BhK1SiK1KIL1KJL1LKL6BSL2BUL3W" +
                "XL3BcL5BhL1SiL1KIM1KJM1LKM7BRM3WUM1KVM2WXM1KYM2WaM7BhM1SiM1KIN1KJN1LKN7BRN9WaN7BhN1SiN1KIO1KJO8D" +
                "RO9WaO8DiO1KIP1KJP8DRP9WaP8DiP1KIQ1KJQ1LKQ9BTQ2WVQ2MXQ1WYQ9BhQ1SiQ1KIR1KJR1SKRMBgR2SiR1KJS1KKS1S" +
                "LSKBfS2ShS1KKT1KLT3SOT4BST6SYT4BcT4SgT1KLU2KUU3KeU2K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "barbell_drake.hatchling",
            name = R.string.titan_form_barbell_drake_hatchling,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 4,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 13,
            head = "SJ1KaJ1KMK1KRK1KSK1WTK1KZK1KaK1WbK1KeK1KLL1KML1SNL2KRL1KSL1WTL6KZL1WaL1KcL2KeL1SfL1KMM1KNM2SPM3K" +
                "SM1WTM4LXM1SYM1KZM1WaM2KcM2SeM1KLN1KMN2DON3SRN1LSN1WTN5BYN1WZN1LaN2ScN2DeN1KLO1KMO2DOO2SQOBBbO1S" +
                "cO2DeO1KLP1KMPIDeP1KLQ1KMQ2DOQ2SQQ2BUQ2BYQ3BbQ1ScQ2DeQ1KLR1KMR2DOR2SQR2BUR2BYR3BbR1ScR2DeR1KMS1K" +
                "NS3SQS4BUS3WXS3BaS4SeS1KNT3KQT1SRT2BTT1WWT2WYT1BZT2SbT3KQU1KRU2STU5WYU2SaU1KTV2SVV1WWV2SVW1K",
            brow = "",
            eye = "SQ2EWQ2ESR2EWR2E",
            smile = "UT2K",
            legLeft = "RV2KQW1KRW3DUW1KQX1KRX3DUX1KRY3K",
            legRight = "YV2KWW1KXW3DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "barbell_drake.juvenile",
            name = R.string.titan_form_barbell_drake_juvenile,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 0,
            faceDy = 1,
            swimLift = 0,
            shadowWidth = 17,
            head = "SF1KaF1KKG1KRG1KSG1WTG1KZG1KaG1WbG1KgG1KJH1KKH1SLH2KRH1KSH1WTH6KZH1WaH1KeH2KgH1ShH1KJI1KKI3SNI5K" +
                "SI1WTI6LZI1WaI4KeI3ShI1KJJ1KKJ2DMJ4SQJ2LSJ1WTJ5BYJ1WZJ1BaJ1LbJ3SeJ2DgJ1ShJ1KJK1KKK2DMK3SPKDBcK2S" +
                "eK2DgK1ShK1KJL1KKL2DML2SOLFBdL1SeL2DgL1ShL1KJM1KKMMDgM1ShM1KJN1KKN2DMN2SON4BUN4BaN3BdN1SeN2DgN1S" +
                "hN1KJO1KKO2DMO1SNO5BUO4BaO4BeO2DgO1ShO1KJP1KKP2DMP2SOPEBcP2SeP2DgP1ShP1KKQ1KLQ2SNQ1KOQ5BTQ1WWQ2W" +
                "YQ4BcQ1SdQ1KeQ2SgQ1KLR3KOR1SPR3BSR7WZR2BbR2SdR3KOS1KPS1SQS2BSS7WZS1BaS2ScS1KPT1KQT2SST1BTT5WYT3S" +
                "bT1KSU7SUV3K",
            brow = "",
            eye = "SN1ETN1WYN1EZN1WSO2EYO2E",
            smile = "UQ2K",
            legLeft = "QU2KPV1KQV3DTV1KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "ZU2KXV1KYV3DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "barbell_drake.adult.power",
            name = R.string.titan_form_barbell_drake_adult_power,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -2,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 24,
            head = "SD1KaD1KHE1KRE1KSE1WTE1KZE1KaE1WbE1KjE1KGF1KHF1SIF3KRF1KSF1WTF6KZF1WaF1KgF3KjF1SkF1KGG1KHG4SLG2K" +
                "OG3KRG1LSG1WTG6LZG1WaG3KeG2KgG4SkG1KFH1KGH2MIH5SNH1KOH4LSH1WTH5BYH1WZH1BaH2LcH1SdH1KeH4SiH2MkH1K" +
                "FI1KGI2MII4SMI1BNI2LPIEBdI2LfI3SiI2MkI1KFJ1KGJ2MIJ3SLJLBgJ2SiJ2MkJ1KFK1KGK2MIK8DRKADcK6DiK2MkK1K" +
                "FL1KGL2MIL2SKL7BSL8BbL6BhL1SiL2MkL1KFM1KGM2MIM2SKM6BSM8BcM5BhM1SiM2MkM1KFN1KGN2MIN2SKN1BLN1MMN4B" +
                "SN8BcN3BfN1MgN1BhN1SiN2MkN1KFO1KGO2MIO2SKO1BLO1MMO8BUO3WXO8BfO1MgO2SiO2MkO1KGP2KIP1SJP1KKP1SLP6B" +
                "RP3WWP4WaP5BfP2ShP1KiP1SjP1KIQ1KKQ1KLQ1SMQ4BQQBWbQ3BeQ2SgQ1KiQ1KLR1KMR2SOR2BQRBWbR1BcR3SfR1KMS2K" +
                "OS3SRS9WaS3SdS2KRT1BST6SYT1BZT1SUU3K",
            brow = "QK1KbK1KRL1KaL1K",
            eye = "QM1ERM1WaM1EbM1WQN2EaN2E",
            smile = "UP2K",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "barbell_drake.adult.engine",
            name = R.string.titan_form_barbell_drake_adult_engine,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -5,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 21,
            head = "SA1KaA1KIB1KRB1KSB1WTB1KZB1KaB1WbB1KiB1KHC1KIC1SJC3KRC1KSC1WTC6KZC1WaC1KfC3KiC1SjC1KHD1KID4SMD2K" +
                "QD2KSD1WTD6LZD1WaD1KdD2KfD4SjD1KHE1KIE6SOE2KQE2LSE1WTE5BYE1WZE1BaE1SbE2KdE6SjE1KHF1KIF1SJF2MLF4S" +
                "PF2LRFABbF1LcF4SgF2MiF1SjF1KHG1KIG1SJG2MLG3SOGFBdG3SgG2MiG1SjG1KHH1KIH1SJH2MLH2SNHHBeH2SgH2MiH1S" +
                "jH1KHI1KII1SJI2MLILDgI2MiI1SjI1KHJ1KIJ1SJJ2MLJ1SMJJBfJ1SgJ2MiJ1SjJ1KHK1KIK1SJK2MLK1SMK4BSK6BaK5B" +
                "fK1SgK2MiK1SjK1KHL1KIL1SJL2MLL1SML4BSL6BaL5BfL1SgL2MiL1SjL1KHM1KIM4SMM2BOM1MPMEBdM1MeM1BfM4SjM1K" +
                "IN1KJN4SNN2BPN1MQN2BSN2WWN3WZN3BcN1MdN5SiN1KJO4KNO1SOO1BPO1MQO2BSO7WZO3BcO1MdO1SeO4KNP1KOP1SPP1B" +
                "QP1MRP9WaP1BbP1McP1SdP1KOQ1KPQ1SQQ2BSQ7WZQ1BaQ2ScQ1KPR1KQR2SSR1BTR5WYR3SbR1KSS7SUT3K",
            brow = "",
            eye = "QK1ERK1WYK1EZK1WQL2EYL2E",
            smile = "UN2K",
            legLeft = "PS3KOT1KPT4DTT1KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZS3KXT1KYT4DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "barbell_drake.adult.flow",
            name = R.string.titan_form_barbell_drake_adult_flow,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -3,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 23,
            head = "SC1KaC1KHD1KRD1KSD1WTD1KZD1KaD1WbD1KjD1KGE1KHE1SIE3KRE1KSE1WTE6KZE1WaE1KgE3KjE1SkE1KGF1KHF4SLF3K" +
                "PF3KSF1WTF6LZF1WaF2KdF3KgF4SkF1KGG1KHG1SIG2MKG4SOG1KPG3LSG1WTG5BYG1WZG1BaG1LbG1ScG1KdG4ShG2MjG1S" +
                "kG1KGH1KHH1SIH2MKH4SOH2LQHCBcH1LdH4ShH2MjH1SkH1KGI1KHI1SII2MKI3SNIHBeI3ShI2MjI1SkI1KGJ1KHJ1SIJ2M" +
                "KJ2SMJJBfJ2ShJ2MjJ1SkJ1KHK1KIK2MKKNDhK2MjK1KHL1KIL2MKL1SLL5BSL6BaL6BgL1ShL2MjL1KHM1KIM2MKM1SLM5B" +
                "SM6BaM6BgM1ShM2MjM1KHN1KIN2MKN1SLNLBgN1ShN2MjN1KHO1KIO4SMO7BTO1WWO2WYO6BeO5SjO1KIP4KMP1SNP4BRP9W" +
                "aP3BdP2SfP4KMQ1KNQ1SOQ3BRQ4WVQ2MXQ3WaQ2BcQ2SeQ1KNR1KOR1SPR2BRR9WaR1BbR2SdR1KOS1KPS3SSS7WZS3ScS1K" +
                "ST7SUU3K",
            brow = "",
            eye = "QL1ERL1WYL1EZL1WQM2EYM2E",
            smile = "UO2K",
            legLeft = "PT3KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "ZT3KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "barbell_drake.titan.power",
            name = R.string.titan_form_barbell_drake_titan_power,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -5,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 24,
            head = "SA1KaA1KHB1KRB1KSB1WTB1KZB1KaB1WbB1KjB1KGC1KHC1SIC2KRC1KSC1WTC6KZC1WaC1KhC2KjC1SkC1KGD1KHD3SKD2K" +
                "OD3KRD1LSD1WTD6LZD1WaD3KfD2KhD3SkD1KFE1KGE2MIE4SME2KOE4LSE1WTE5BYE1WZE1BaE2LcE1SdE2KfE3SiE2MkE1K" +
                "FF1KGF2MIF4SMF3LPFEBdF2LfF3SiF2MkF1KFG1KGG2MIG2SKGNBhG1SiG2MkG1KFH1KGH2MIH1SJHPBiH2MkH1KFI1KGI2M" +
                "II6DPICDcI6DiI2MkI1KFJ1KGJ2MIJ7BQJABbJ7BiJ2MkJ1KFK1KGK2MIK6BQKABcK6BiK2MkK1KFL1KGL2MIL6BQLABcL6B" +
                "iL2MkL1KFM1KGM2MIM1BJM1MKMNBhM3MkM1KGN2KIN1BJN1MKN9BTN1WWN2WYN9BhN1MiN1SjN1KHO1KIO1SJO7BQOBWbO6B" +
                "hO2SjO1KIP1KJP1SKP6BQPBWbP5BgP2SiP1KJQ1KKQ2SMQ3BPQDWcQ2BeQ3ShQ1KKR2KMR2SOR2BQRBWbR1BcR3SfR2KMS2K" +
                "OS3SRS9WaS3SdS2KRT9STU5K",
            brow = "OI1KbI1KPJ1KaJ1K",
            eye = "OK1EPK1WaK1EbK1WOL2EaL2E",
            smile = "UN2K",
            legLeft = "MT5KLU1KMU6DSU1KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "aT5KYU1KZU6DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "barbell_drake.titan.engine",
            name = R.string.titan_form_barbell_drake_titan_engine,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -8,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 23,
            head = "S71Ka71KH81KR81KS81WT81KZ81Ka81Wb81Kj81KG91KH91SI93KR91KS91WT96KZ91Wa91Kg93Kj91Sk91KGA1KHA4SLA2K" +
                "PA3KSA1WTA6LZA1WaA2KeA2KgA4SkA1KGB1KHB6SNB2KPB3LSB1WTB5BYB1WZB1BaB1LbB1ScB2KeB6SkB1KGC1KHC2MJC5S" +
                "OC2LQCCBcC1LdC5SiC2MkC1KGD1KHD2MJD4SNDHBeD4SiD2MkD1KGE1KHE2MJE3SMEJBfE3SiE2MkE1KGF1KHF2MJF2SLFLB" +
                "gF2SiF2MkF1KGG1KHG2MJGPDiG2MkG1KGH1KHH2MJH1SKHNBhH1SiH2MkH1KGI1KHI2MJI1SKI6BSI8BcI5BhI1SiI2MkI1K" +
                "GJ1KHJ2MJJ1SKJ6BSJ8BcJ5BhJ1SiJ2MkJ1KGK1KHK2MJK1SKK2BMK1MNKIBfK1MgK1BhK1SiK2MkK1KHL1KIL2SKLABWL1W" +
                "XLABhL2SjL1KHM1KIM3SLM2BNM1MOM4BSM7WZM5BeM1MfM4SjM1KIN3KLN1SMN1BNN1MON3BRN9WaN4BeN1MfN1SgN3KLO1K" +
                "MO1SNO1BOO1MPO1BQOBWbO2BdO1MeO1SfO1KMP1KNP1SOP3BRP9WaP2BcP2SeP1KNQ1KOQ1SPQ2BRQ9WaQ1BbQ2SdQ1KOR1K" +
                "PR3SSR7WZR3ScR1KSS7SUT3K",
            brow = "",
            eye = "QI1ERI1WaI1EbI1WQJ2EaJ2E",
            smile = "UL2K",
            legLeft = "OS4KNT1KOT5DTT1KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "ZS4KXT1KYT5DdT1KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "barbell_drake.titan.flow",
            name = R.string.titan_form_barbell_drake_titan_flow,
            palette = listOf(
                Color(0xFF3E6E5C),
                Color(0xFF2B4F42),
                Color(0xFF5E9480),
                Color(0xFFB8BCC4),
                Color(0xFFDCE8D9),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -6,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 24,
            head = "S91Ka91KHA1KRA1KSA1WTA1KZA1KaA1WbA1KjA1KGB1KHB1SIB2KRB1KSB1WTB6KZB1WaB1KgB3KjB1SkB1KGC1KHC3SKC3K" +
                "PC2KRC1LSC1WTC6LZC1WaC2KeC2KgC4SkC1KGD1KHD6SND2KPD3LSD1WTD5BYD1WZD1BaD1LbD1ScD2KeD6SkD1KFE1KGE2M" +
                "IE5SNE3LQECBcE2LeE4SiE2MkE1KFF1KGF2MIF4SMFJBfF3SiF2MkF1KFG1KGG2MIG3SLGLBgG2SiG2MkG1KFH1KGH2MIH2S" +
                "KHNBhH1SiH2MkH1KFI1KGI2MIIQDiI2MkI1KFJ1KGJ2MIJ1SJJPBiJ2MkJ1KFK1KGK2MIK1SJK7BSK8BcK6BiK2MkK1KFL1K" +
                "GL2MIL1SJL7BSL8BcL6BiL2MkL1KFM1KGM2MIM1SJMPBiM2MkM1KGN2KIN2SKN8BSN2WWN3WZN7BgN3SjN1KIO2KKO1SLO6B" +
                "RO9WaO5BfO2ShO2KKP1KLP1SMP4BQPBWbP3BeP2SgP1KLQ1KMQ1SNQ3BQQ5WVQ2MXQ4WbQ2BdQ2SfQ1KMR1KNR2SPR2BRR9W" +
                "aR1BbR3SeR1KNS2KPS2SRS1BSS7WZS3ScS2KRT1BST6SYT1BZT1SUU3K",
            brow = "",
            eye = "QK1ERK1WaK1EbK1WQL2EaL2E",
            smile = "UN2K",
            legLeft = "OT3KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "aT3KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "metronome_mantis.hatchling",
            name = R.string.titan_form_metronome_mantis_hatchling,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 0,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 6,
            head = "SF1KaF1KRG1KSG1DTG1KZG1KaG1DbG1KRH1KSH1DTH1KYH1KZH1DaH1KSI1KTI1DUI1KXI1KYI1DZI1KRJ3KUJ1DVJ3KYJ1D" +
                "ZJ1KQK1KRK7LYK2SaK1KQL1KRL1SSL6BYL1SZL1KRM1KUM2BYM1SZM1KQN1KUN2BYN1KbN1KPO1KQO1SRO2KTO1LUO2BWO1S" +
                "XO1KaO1KbO1ScO1KPP1KQP2SSP1KTP1LWP1BXP1SYP2KaP2ScP1KPQ1KQQ1SRQ1KSQ1STQ1LUQ3BXQ1SYQ1KZQ1SaQ1KbQ1S" +
                "cQ1KPR1KQR1SRR2KTR1SUR3BXR2SZR2KbR1ScR1KQS1KRS1SSS1KTS1LUS3BXS1SYS2KaS1SbS1KQT1KRT1SST1KTT1LUT3B" +
                "XT1SYT2KaT1SbT1KRU2KTU1LUU3BXU1SYU1KaU1KTV1LUV2SWV1BXV1S",
            brow = "",
            eye = "SM2EWM2ERN1KSN2EWN2E",
            smile = "UP2K",
            legLeft = "SV1KRW1KSW3DVW1KRX1KSX3DVX1KSY3K",
            legRight = "YV1KWW3DZW1KWX3DZX1KWY3K",
        ),
        TitanFormArt(
            key = "metronome_mantis.juvenile",
            name = R.string.titan_form_metronome_mantis_juvenile,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = -6,
            faceDy = -4,
            swimLift = 0,
            shadowWidth = 8,
            head = "R91Ka91KQA1KRA1DSA1KZA1KaA1DbA1KRB2KZB2KRC1KSC1DTC1KYC1KZC1DaC1KSD1KTD1DUD1KXD1KYD1DZD1KPE5KUE1D" +
                "VE3KYE1DZE3KOF1KPF1SQFALaF2ScF1KPG1KQG9BZG2SbG1KPH1KQH1SRH8BZH1SaH1KQI1KRI1SUI4BPJ1KRJ1KUJ3BXJ1S" +
                "cJ1KOK1KPK1SQK1KSK1KTK4BXK1SYK1KbK1KcK1SdK1KOL1KPL2SRL1KSL2LWL2BYL1SZL2KbL2SdL1KOM1KPM1SQM1KRM1S" +
                "SM1LTM5BYM1SZM1KaM1SbM1KcM1SdM1KON1KPN1SQN2KSN1STN5BYN2SaN2KcN1SdN1KOO1KPO1SQO2KSO1LTO5BYO1SZO1K" +
                "bO1KcO1SdO1KOP1KPP1SQP2KSP1LTP5BYP1SZP1KbP1KcP1SdP1KPQ1KQQ1SRQ1KSQ1LTQ5BYQ1SZQ2KbQ1ScQ1KQR2KSR1L" +
                "TR5BYR1SZR1KbR1KRS1KSS1LTS5BYS1SZS1KRT1KST1LTT1BUT2SWT2BYT1SZT1K",
            brow = "",
            eye = "SI1ETI1WYI1EZI1WaI1KSJ2EYJ2EaJ1KZK1K",
            smile = "UL2K",
            legLeft = "RU1KSU3DVU1KRV1KSV3DVV1KRW1KSW3DVW1KRX1KSX3DVX1KSY3K",
            legRight = "WU3DZU1KWV3DZV1KWW3DZW1KWX3DZX1KWY3K",
        ),
        TitanFormArt(
            key = "metronome_mantis.adult.power",
            name = R.string.titan_form_metronome_mantis_adult_power,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -8,
            faceDy = -6,
            swimLift = 0,
            shadowWidth = 15,
            head = "Q71Kb71KP81KQ81DR81Ka81Kb81Dc81KQ91KR91DS91KZ91Ka91Db91KRA1KSA1DTA1KYA1KZA1DaA1KSB1KTB1DUB1KXB1K" +
                "YB1DZB1KLC9KUC1DVC3KYC1DZC7KKD1KLD1SMDILeD2SgD1KLE1KME2SOE2BRE8BaE2BcE3SfE1KMF2KOF1SPF2BSF6BZF2B" +
                "bF2SdF2KOG1KPG1SSG6BaG2ScG1KMH1KPH1KSH6BaH1SbH1KfH1KLI1KMI1SNI1KRI8BZI1SaI1KeI1KfI1SgI1KMJ1KNJ1S" +
                "OJ1KQJ1KRJ1LSJ2BWJ3BZJ1SaJ1KdJ1KeJ1SfJ1KMK1KNK2SPK1KQK2LSK8BaK1SbK2KdK2SfK1KLL1KML1MNL1SOL1KPL1S" +
                "QL1LRL9BaL1SbL1KcL1SdL1KeL1MfL1KLM1KMM1MNM1SOM1KPM1SQMABaM1SbM1KcM1SdM1KeM1MfM1KMN1KNN1SON1KPN1L" +
                "QNABaN1SbN3KeN1SfN1KMO1KNO1SOO1KPO1LQOABaO1SbO1KdO1KeO1SfO1KMP1KNP1SOP1KPP1LQPABaP1SbP1KdP1KeP1S" +
                "fP1KNQ2KPQ1SQQABaQ1SbQ1KeQ1KPR1KQRABaR1SbR1KPS1KQS1LRS3BUS2SWS4BaS1SbS1K",
            brow = "QE1KZE1KRF1KYF1K",
            eye = "QG1ERG1WYG1EZG1WQH2EYH2EQI1K",
            smile = "UJ2K",
            legLeft = "PT1KQT5DVT1KPU1KQU5DVU1KPV1KQV5DVV1KPW1KQW5DVW1KPX1KQX5DVX1KQY5K",
            legRight = "WT5DbT1KWU5DbU1KWV5DbV1KWW5DbW1KWX5DbX1KWY5K",
        ),
        TitanFormArt(
            key = "metronome_mantis.adult.engine",
            name = R.string.titan_form_metronome_mantis_adult_engine,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -11,
            faceDy = -9,
            swimLift = 0,
            shadowWidth = 11,
            head = "Q41Kb41KP51KQ51DR51Ka51Kb51Dc51KQ61KR61DS61KZ61Ka61Db61KR71KS71DT71KY71KZ71Da71KS81KT81DU81KX81K" +
                "Y81DZ81KN97KU91DV93KY91DZ95KMA1KNA1SOAELcA2SeA1KNB1KOB1SPBCBbB2SdB1KOC1KPC1SQCABaC2ScC1KPD1KQD1S" +
                "RD1BUD4BaD1SbD1KOE1KQE1KRE1SUE4BaE1KdE1KNF1KOF1SPF1KRF1KSF6BYF1ScF1KdF1SeF1KNG1KOG1SPG1KRG1KSG1L" +
                "TG1BWG2BYG1SZG1KcG1KdG1SeG1KNH1KOH2SQH2KSH1LTH5BYH1SZH1KbH1KcH2SeH1KNI1KOI2SQI1KRI2LTI2BVI1MWI3B" +
                "ZI1SaI2KcI2SeI1KNJ1KOJ1SPJ1KQJ1SRJ1LSJ3BVJ1MWJ3BZJ1SaJ1KbJ1ScJ1KdJ1SeJ1KNK1KOK1SPK1MQK1KRK1SSK3B" +
                "VK1MWK3BZK2SbK1KcK1MdK1SeK1KOL1KPL1SQL1MRL1LSL3BVL1MWL3BZL1SaL1KbL1McL1SdL1KOM1KPM1SQM1MRM1LSM3B" +
                "VM1MWM3BZM1SaM1KbM1McM1SdM1KPN2KRN1LSN3BVN1MWN3BZN1SaN3KOO1KPO1SQO1KRO1MSO3BVO1MWO3BZO1SaO1MbO1K" +
                "cO1SdO1KPP2KRP1LSP3BVP1MWP3BZP1SaP1KcP1KQQ1KRQ1SSQ6BYQ2SaQ1KSR2BUR2SWR2BYR1S",
            brow = "",
            eye = "SD1ETD1WYD1EZD1WSE2EYE2EZF1K",
            smile = "UG2K",
            legLeft = "RR1KQS1KRS4DVS1KQT1KRT4DVT1KQU1KRU4DVU1KQV1KRV4DVV1KQW1KRW4DVW1KQX1KRX4DVX1KRY4K",
            legRight = "ZR1KWS4DaS1KWT4DaT1KWU4DaU1KWV4DaV1KWW4DaW1KWX4DaX1KWY4K",
        ),
        TitanFormArt(
            key = "metronome_mantis.adult.flow",
            name = R.string.titan_form_metronome_mantis_adult_flow,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -9,
            faceDy = -7,
            swimLift = 0,
            shadowWidth = 13,
            head = "Q61Kb61KP71KQ71DR71Ka71Kb71Dc71KQ81KR81DS81KZ81Ka81Db81KR91KS91DT91KY91KZ91Da91KSA1KTA1DUA1KXA1K" +
                "YA1DZA1KMB8KUB1DVB3KYB1DZB5KLC1KMC1SNCFLcC2SeC1KMD1KND1SODDBbD2SdD1KNE1KOE1SPEBBaE2ScE1KOF1KPF1S" +
                "SF6BaF1SbF1KNG1KPG1KSG6BaG1KeG1KMH1KNH1SOH1KRH1SSH5BXH2SdH1KeH1SfH1KMI1KNI2SPI1KRI1KSI2BWI1BXI1S" +
                "YI2KcI1KdI2SfI1KNJ1KOJ2SQJ1KRJ2LTJ5BYJ1LZJ1SaJ2KcJ2SeJ1KNK1KOK1SPK1KQK1SRK1LSK7BZK1SaK1KbK1ScK1K" +
                "dK1SeK1KNL1KOL1SPL1KQL1SRL8BZL1SaL1KbL1ScL1KdL1SeL1KOM2KQM1LRM8BZM1SaM2KdM1KNN1KON1SPN1KQN1LRN8B" +
                "ZN1SaN1KcN1KdN1SeN1KNO1KOO1SPO1KQO1LRO8BZO1SaO1KcO1KdO1SeO1KNP1KOP1SPP1KQP1LRP4BVP2MXP2BZP1SaP1K" +
                "cP1KdP1SeP1KOQ2KQQ1LRQ8BZQ1SaQ1KdQ1KPR1KQR1SRR8BZR1SaR1KQS1KRS3BUS2SWS3BZS1SaS1K",
            brow = "",
            eye = "QF1ERF1WYF1EZF1WQG2EYG2EQH1KZH1K",
            smile = "UI2K",
            legLeft = "QT1KRT4DVT1KQU1KRU4DVU1KQV1KRV4DVV1KQW1KRW4DVW1KQX1KRX4DVX1KRY4K",
            legRight = "WT4DaT1KWU4DaU1KWV4DaV1KWW4DaW1KWX4DaX1KWY4K",
        ),
        TitanFormArt(
            key = "metronome_mantis.titan.power",
            name = R.string.titan_form_metronome_mantis_titan_power,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -12,
            faceDy = -9,
            swimLift = 0,
            shadowWidth = 19,
            head = "Q31Kc31KP41KQ41DR41Kb41Kc41Dd41KP51KQ51DR51Ka51Kb51Dc51KQ61KR61DS61KZ61Ka61Db61KR71KS71DT71KY71K" +
                "Z71Da71KS81KT81DU81KX81KY81DZ81KJ9BKU91DV93KY91DZ99KIA1KJA1SKAMLgA2SiA1KJB1KKB2SMB4BRBABcB2BeB3S" +
                "hB1KKC2KMC1SNC4BSC8BbC2BdC2SfC2KMD1KND1SOD2BSD8BcD2SeD1KNE1KOE1SPE1BSE8BcE1SdE1KLF1KOF1KPF2SRF8B" +
                "ZF3ScF1KgF1KKG1KLG1SMG1KPG2KRG1SSG2BWG2BYG2SaG2KfG1KgG1ShG1KKH1KLH2SNH1KPH3KSH6BYH1SZH3KeH1KfH2S" +
                "hH1KLI1KMI2SOI1KPI4LTI6BZI2LbI1ScI2KeI2SgI1KKJ2KMJ1SNJ1KOJ1SPJ1LQJBBbJ1ScJ1KdJ1SeJ1KfJ1SgJ1KJK1K" +
                "KK1MLK1KMK1SNK1KOK1SPKCBbK1ScK1KdK1SeK1KfK1SgK1MhK1KJL1KKL1MLL1KML1SNL1KOL1LPLCBbL1ScL3KfL1SgL1M" +
                "hL1KKM2KMM1SNM1KOM1LPMCBbM1ScM1KeM1KfM1SgM1KLN1KMN1SNN1KON1LPNCBbN1ScN1KeN1KfN1SgN1KLO1KMO1SNO1K" +
                "OO1LPOCBbO1ScO1KeO1KfO1SgO1KMP2KOP1LPPCBbP1ScP1KfP1KNQ1KOQ1LPQCBbQ1ScQ1KNR1KOR1SPRCBbR1ScR1KOS1K" +
                "PS5BUS2SWS5BbS1ScS1K",
            brow = "QB1KbB1KRC1KaC1K",
            eye = "QD1ERD1WaD1EbD1WQE2EaE2E",
            smile = "UG2K",
            legLeft = "OT1KPT6DVT1KOU1KPU6DVU1KOV1KPV6DVV1KOW1KPW6DVW1KOX1KPX6MVX1KPY6K",
            legRight = "WT6DcT1KWU6DcU1KWV6DcV1KWW6DcW1KWX6McX1KWY6K",
        ),
        TitanFormArt(
            key = "metronome_mantis.titan.engine",
            name = R.string.titan_form_metronome_mantis_titan_engine,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -13,
            faceDy = -11,
            swimLift = 0,
            shadowWidth = 15,
            head = "Q21Kc21KP31KQ31DR32Ka32Kc31Dd31KP41KQ41DR41KS41DT41KY42Ka41Db42KQ52KS51DT52KX51KY51DZ52KL69KU61D" +
                "V63KY61DZ67KK71KL71SM7ILe72Sg71KL81KM81SN8GBd82Sf81KM91KN91SO9EBc92Se91KNA1KOA1SPACBbA2SdA1KOB1K" +
                "PB1SSB6BaB2ScB1KNC1KPC1KSC6BaC1SbC1KeC1KMD1KND1SOD1KRD1SSD6BYD2SaD1KdD1KeD1SfD1KME1KNE1SOE1KRE1K" +
                "SE2BWE2BYE1SZE1KdE1KeE1SfE1KMF1KNF2SPF2KRF2LTF6BZF1SaF1KcF1KdF2SfF1KMG1KNG1SOG1KPG1SQG2LSG3BVG1M" +
                "WG4BaG1SbG1KcG1SdG1KeG1SfG1KNH1KPH1KQH5BVH1MWH4BaH1SbH2KeH1KMI1KNI1SOI1KPI1SQI1LRI4BVI1MWI4BaI1S" +
                "bI1KcI1SdI1KeI1SfI1KMJ1KNJ1MOJ2KQJ1SRJ4BVJ1MWJ4BaJ2ScJ2KeJ1MfJ1KMK1KNK1SOK1MPK1KQK1LRK4BVK1MWK4B" +
                "aK1SbK1KdK1KeK1MfK1KNL1KOL1MPL1KQL1LRL4BVL1MWL4BaL1SbL2KdL1MeL1KNM1KOM1MPM1KQM1LRM4BVM1MWM4BaM1S" +
                "bM1KcM1MdM1SeM1KNN1KON1SPN1MQN1LRN4BVN1MWN4BaN1SbN1KcN1MdN1SeN1KOO2KQO1LRO4BVO1MWO4BaO1SbO3KPP1K" +
                "QP1LRP9BaP1SbP1KPQ1KQQ1LRQ9BaQ1SbQ1KPR1KQR1LRR3BUR2SWR4BaR1SbR1K",
            brow = "",
            eye = "QB1ERB1WYB1EZB1WQC2EYC2EQD1K",
            smile = "UE2K",
            legLeft = "PS1KQS5DVS1KPT1KQT5DVT1KPU1KQU5DVU1KPV1KQV5DVV1KPW1KQW5DVW1KPX1KQX5MVX1KQY5K",
            legRight = "WS5DbS1KWT5DbT1KWU5DbU1KWV5DbV1KWW5DbW1KWX5MbX1KWY5K",
        ),
        TitanFormArt(
            key = "metronome_mantis.titan.flow",
            name = R.string.titan_form_metronome_mantis_titan_flow,
            palette = listOf(
                Color(0xFF8DBF3F),
                Color(0xFF6A9A2A),
                Color(0xFFB5DD6E),
                Color(0xFF3F5A1C),
                Color(0xFFF4F1E4),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -13,
            faceDy = -9,
            swimLift = 0,
            shadowWidth = 15,
            head = "Q21Kc21KP31KQ31DR31Kb31Kc31Dd31KP41KQ41DR41Ka41Kb41Dc41KQ51KR51DS51KZ51Ka51Db51KR61KS61DT61KY61K" +
                "Z61Da61KS71KT71DU71KX71KY71DZ71KL89KU81DV83KY81DZ87KK91KL91SM9ILe92Sg91KLA1KMA1SNAGBdA2SfA1KMB1K" +
                "NB1SOBEBcB2SeB1KNC1KOC1SPCCBbC2SdC1KOD1KPD1SSD8BcD1KME1KPE1KSE7BZE1SfE1KLF1KMF1SNF1KRF1SSF6BYF2S" +
                "eF1KfF1SgF1KLG1KMG2SOG1KQG2KSG2BWG2BYG1SZG2KdG1KeG2SgG1KLH1KMH2SOH2KQH3LTH6BZH1LaH1SbH1KdH1KeH2S" +
                "gH1KMI1KNI2SPI2LRI9BaI1SbI2KdI2SfI1KMJ1KNJ1SOJ1KPJ1SQJABaJ1SbJ1KcJ1SdJ1KeJ1SfJ1KMK1KNK1SOK1KPK1S" +
                "QKABaK1SbK1KcK1SdK1KeK1SfK1KML1KNL1SOL1KPL1LQLABaL1SbL3KeL1SfL1KMM1KNM1SOM1KPM1LQMABaM1SbM1KdM1K" +
                "eM1SfM1KMN1KNN1SON1KPN1LQNABaN1SbN1KdN1KeN1SfN1KMO1KNO1SOO1KPO1LQO5BVO2MXO3BaO1SbO1KdO1KeO1SfO1K" +
                "NP2KPP1LQPABaP1SbP1KeP1KOQ1KPQ1LQQABaQ1SbQ1KOR1KPR1SQRABaR1SbR1KPS1KQS4BUS2SWS4BaS1SbS1K",
            brow = "",
            eye = "QD1ERD1WaD1EbD1WQE2EaE2EcE1KQF1KaF2K",
            smile = "UG2K",
            legLeft = "PT1KQT5DVT1KPU1KQU5DVU1KPV1KQV5DVV1KPW1KQW5DVW1KPX1KQX5MVX1KQY5K",
            legRight = "WT5DbT1KWU5DbU1KWV5DbV1KWW5DbW1KWX5MbX1KWY5K",
        ),
        TitanFormArt(
            key = "atlas.hatchling",
            name = R.string.titan_form_atlas_hatchling,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = 1,
            faceDy = 4,
            swimLift = 3,
            shadowWidth = 7,
            head = "UG3KSH2KUH3WXH2KRI1KSI1WTI3LWI3WZI1KRJ1KSJ7WZJ1KRK1KSK7WZK1KPLDKOM1KPM2LRM1SSM1KYM1KZM2LbM1ScM1K" +
                "ON1KPN1LQN1BRN1SSN1KUN3KYN1KZN1LaN1BbN1ScN1KOO1KPO3SSO2KUO2LWO1SXO2KZO3ScO1KPP4KTP2LVP2BXP1SYP4K" +
                "QQ3KTQ1LYQ3KPR1KQR4LYR2LaR1SbR1KPS1KQS1SRS8BZS2SbS1KQT1KRT3BWT3BZT1SaT1KQU1KRU1SSU6BYU2SaU1KSV1B" +
                "TV4SXV1BYV1SVW1K",
            brow = "",
            eye = "UQ4EUR4E",
            smile = "UT2K",
            legLeft = "RV1KQW1KRW3DUW1KQX1KRX3DUX1KRY3K",
            legRight = "ZV1KWW1KXW3DaW1KWX1KXX3DaX1KXY3K",
        ),
        TitanFormArt(
            key = "atlas.juvenile",
            name = R.string.titan_form_atlas_juvenile,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFF9A9A9A),
            ),
            gearDy = -4,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 11,
            head = "TB5KRC2KTC5WYC2KQD1KRD2WTD3LWD4WaD1KQE1KRE2WTE2LVE5WaE1KQF1KRF9WaF1KRG1KSG7WZG1KNH3KSH3KVH1WWH3K" +
                "bH3KMI1KNI2LPI1SQI1KVI1KaI1KbI2LdI1SeI1KMJ1KNJ1LOJ1BPJ1SQJ1KTJ5KaJ1KbJ1LcJ1BdJ1SeJ1KMK1KNK1LOK1B" +
                "PK1SQK1KSK1KTK4LXK1SYK1KaK1KbK1LcK1BdK1SeK1KML1KNL3SQL2KSL2LUL4BYL1SZL2KbL3SeL1KNM3KUM2BYM1SZM1K" +
                "bM3KON4KUN2BYN1SZN4KNO1KOO5LTO6BZO3LcO1SdO1KNP1KOP1SPP5BWP5BbP2SdP1KOQ1KPQCBbQ1ScQ1KOR1KPR1SQRAB" +
                "aR2ScR1KPS1KQSABaS1SbS1KPT1KQT1LRT9BaT1SbT1KPU1KQU1LRU1BSU6SYU2BaU1SbU1KUV3K",
            brow = "",
            eye = "RM1KSM1ETM1WWM1EXM1WSN2EWN2E",
            smile = "UP2K",
            legLeft = "PV1KQV3DTV1KPW1KQW3DTW1KPX1KQX3DTX1KQY3K",
            legRight = "XV1KYV3DbV1KXW1KYW3DbW1KXX1KYX3DbX1KYY3K",
        ),
        TitanFormArt(
            key = "atlas.adult.power",
            name = R.string.titan_form_atlas_adult_power,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -4,
            faceDy = 0,
            swimLift = 0,
            shadowWidth = 18,
            head = "VB1KQC5KVC1MWC5KOD2KQD2MSD4LWD5MbD2KNE1KOE4MSE4LWE7MdE1KNF1KOFFMdF1KOG2KQGBMbG2KKH3KQH5KVH1MWH5K" +
                "eH3KJI1KKI2LMI1SNI1KVI1KdI1KeI2LgI1ShI1KJJ1KKJ1LLJ1BMJ1SNJ1KTJ4KYJ1KdJ1KeJ1LfJ1BgJ1ShJ1KJK1KKK1L" +
                "LK1BMK1SNK1KTK4LYK1SZK1KdK1KeK1LfK1BgK1ShK1KJL1KKL3SNL1KQL1KRL2LUL2BXL2BZL1SaL1KdL1KeL3ShL1KJM7K" +
                "QM2LUM2BYM2BaM1SbM6KIN1KJN1SKN7LRN1BUN2BYN3BbN5LgN1ShN1KJO1KKO1SLOKBfO2ShO1KKP1KLP1SMP8BWP8BeP2S" +
                "gP1KLQ1KMQIBeQ1SfQ1KLR1KMR1SNRGBdR2SfR1KMS1KNS1SOSEBcS2SeS1KNT1KOT4BST6SYT4BcT1SdT1KUU3K",
            brow = "SJ1KXJ1KRK2KXK1KTL1KWL1K",
            eye = "SM1ETM1WWM1EXM1WSN2EWN2E",
            smile = "UP2K",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5DTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5DdX1KYY5K",
        ),
        TitanFormArt(
            key = "atlas.adult.engine",
            name = R.string.titan_form_atlas_adult_engine,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -7,
            faceDy = -3,
            swimLift = 0,
            shadowWidth = 13,
            head = "S87KQ92KS97MZ92KPA1KQA2MSA4LWA5MbA1KPB1KQB3MTB2LVB6MbB1KPC1KQCBMbC1KQD1KRD9MaD1KME3KRE4KVE1MWE4K" +
                "cE3KLF1KMF2LOF1SPF1KVF1KbF1KcF2LeF1SfF1KLG1KMG1LNG1BOG1SPG1KTG5KbG1KcG1LdG1BeG1SfG1KLH1KMH1LNH1B" +
                "OH1SPH1KSH1KTH4LXH1SYH1KbH1KcH1LdH1BeH1SfH1KLI1KMI1LNI1BOI1SPI1KRI1KSI2LUI4BYI1SZI1KbI1KcI1LdI1B" +
                "eI1SfI1KLJ1KMJ3SPJ2KRJ1LUJ2BYJ1BZJ1SaJ2KcJ3SfJ1KMK5KRK1LUK2BYK1BZK1SaK5KLL1KML1SNL5LSL8BaL3LdL2S" +
                "fL1KMM1KNM7BWM7BdM1SeM1KMN1KNN1SONEBcN2SeN1KNO1KOOEBcO1SdO1KNP1KOP1SPPCBbP2SdP1KOQ1KPQCBbQ1ScQ1K" +
                "OR1KPR1SQRABaR2ScR1KQS2BSS6SYS2BaS1SUT3K",
            brow = "",
            eye = "SJ1ETJ1WWJ1EXJ1WSK2EWK2E",
            smile = "UM2K",
            legLeft = "PS1KOT1KPT4DTT1KOU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "bS1KXT1KYT4DcT1KXU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "atlas.adult.flow",
            name = R.string.titan_form_atlas_adult_flow,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -5,
            faceDy = -1,
            swimLift = 0,
            shadowWidth = 15,
            head = "SA7KQB2KSB7MZB2KPC1KQC2MSC4LWC5MbC1KOD1KPD3MSD3LVD7McD1KOE1KPEDMcE1KPF2KRF9MaF2KLG3KRG4KVG1MWG4K" +
                "dG3KKH1KLH2LNH1SOH1KVH1KcH1KdH2LfH1SgH1KKI1KLI1LMI1BNI1SOI1KTI5KcI1KdI1LeI1BfI1SgI1KKJ1KLJ1LMJ1B" +
                "NJ1SOJ1KRJ2KTJ4LXJ1SYJ2KcJ1KdJ1LeJ1BfJ1SgJ1KKK1KLK3SOK1KQK1KRK3LUK4BYK1LZK1SaK1KcK1KdK3SgK1KLL3K" +
                "QL1KRL1LUL2BYL1BZL1SaL1KdL3KLM6KRM1LUM2BYM1BZM1SaM6KKN1KLN1SMN6LSN8BaN4LeN2SgN1KLO1KMO1SNO7BWO7B" +
                "dO2SfO1KMP1KNPGBdP1SeP1KMQ1KNQ1SOQEBcQ2SeQ1KNR1KOREBcR1SdR1KNS1KOS1SPSCBbS2SdS1KOT1KPT3BST6SYT3B" +
                "bT1ScT1KUU3K",
            brow = "",
            eye = "SL1ETL1WWL1EXL1WSM2EWM2E",
            smile = "UO2K",
            legLeft = "OU1KPU4DTU1KOV1KPV4DTV1KOW1KPW4DTW1KOX1KPX4DTX1KPY4K",
            legRight = "XU1KYU4DcU1KXV1KYV4DcV1KXW1KYW4DcW1KXX1KYX4DcX1KYY4K",
        ),
        TitanFormArt(
            key = "atlas.titan.power",
            name = R.string.titan_form_atlas_titan_power,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFFE0533D),
            ),
            gearDy = -8,
            faceDy = -2,
            swimLift = 0,
            shadowWidth = 21,
            head = "T75KP84KT85MY84KN92KP93MS93LV97Mc92KMA1KNA4MRA5LWA8MeA1KMB1KNB5MSB2LUBAMeB1KNC1KOCFMdC1KOD1KPDDM" +
                "cD1KIE3KPE6KVE1MWE6KgE3KHF1KIF2LKF1SLF1KVF1KfF1KgF2LiF1SjF1KHG1KIG1LJG1BKG1SLG1KSG7KfG1KgG1LhG1B" +
                "iG1SjG1KHH1KIH1LJH1BKH1SLH1KQH2KSH6LYH1SZH2KfH1KgH1LhH1BiH1SjH1KHI1KII1LJI1BKI1SLI1KPI1KQI2LTI6B" +
                "aI1SbI1KfI1KgI1LhI1BiI1SjI1KHJ1KIJ3SLJ1KPJ1KQJ1LRJ2BUJ4BZJ1BaJ1SbJ1KfJ1KgJ3SjJ1KIK3KOK1KPK1SQK1L" +
                "RK1BUK4BaK2ScK1KgK3KIL8KQL2BUL4BaL1SbL8KHM1KIM1SJM8LRMABbM6LhM2SjM1KIN1KJNBBWNBBhN1SiN1KIO1KJO1S" +
                "KOMBgO2SiO1KJP1KKP1SLPKBfP2ShP1KKQ1KLQKBfQ1SgQ1KKR1KLR1SMRIBeR2SgR1KLS1KMS1SNSGBdS2SfS1KNT4BRT8S" +
                "ZT4BdT1STU5K",
            brow = "SI1KZI1KTJ1KYJ1K",
            eye = "SK1ETK1WYK1EZK1WSL2EYL2E",
            smile = "UN2K",
            legLeft = "MT1KLU1KMU6DSU1KLV1KMV6DSV1KLW1KMW6DSW1KLX1KMX6MSX1KMY6K",
            legRight = "eT1KYU1KZU6DfU1KYV1KZV6DfV1KYW1KZW6DfW1KYX1KZX6MfX1KZY6K",
        ),
        TitanFormArt(
            key = "atlas.titan.engine",
            name = R.string.titan_form_atlas_titan_engine,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFF4C9BE8),
            ),
            gearDy = -12,
            faceDy = -5,
            swimLift = 0,
            shadowWidth = 17,
            head = "V31KR44KV41MW44KP52KR59Ma52KO61KP63MS64LW66Mc61KO71KP73MS74LW76Mc71KO81KP8DMc81KO91KP9DMc91KPA2K" +
                "RA9MaA2KKB3KRB4KVB1MWB4KeB3KJC1KKC2LMC1SNC1KVC1KdC1KeC2LgC1ShC1KJD1KKD1LLD1BMD1SND1KTD5KdD1KeD1L" +
                "fD1BgD1ShD1KJE1KKE1LLE1BME1SNE1KRE2KTE4LXE1SYE2KdE1KeE1LfE1BgE1ShE1KJF1KKF1LLF1BMF1SNF1KQF1KRF3L" +
                "UF4BYF1LZF1SaF1KdF1KeF1LfF1BgF1ShF1KJG1KKG1LLG1BMG1SNG1KQG1KRG1LSG7BZG1SaG1KdG1KeG1LfG1BgG1ShG1K" +
                "JH1KKH3SNH1KPH1KQH1SRH1LUH2BYH1BZH2SbH1KdH1KeH3ShH1KKI7KRI1BUI2BYI1BZI1SaI7KJJ1KKJ1SLJ7LSJ8BaJ5L" +
                "fJ2ShJ1KKK1KLK9BWK9BfK1SgK1KKL1KLL1SMLIBeL2SgL1KLM1KMMIBeM1SfM1KLN1KMN1LNNHBeN1SfN1KLO1KMO1SNOGB" +
                "dO2SfO1KMP1KNPGBdP1SeP1KMQ1KNQ1SOQEBcQ2SeQ1KNR1KOREBcR1SdR1KNS1KOS1LPS3BSS6SYS4BcS1SdS1KUT3K",
            brow = "",
            eye = "SH1ETH1WWH1EXH1WSI2EWI2E",
            smile = "UK2K",
            legLeft = "NT1KOT5DTT1KNU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XT1KYT5DdT1KXU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
        TitanFormArt(
            key = "atlas.titan.flow",
            name = R.string.titan_form_atlas_titan_flow,
            palette = listOf(
                Color(0xFF9A8F84),
                Color(0xFF746A60),
                Color(0xFFBDB3A8),
                Color(0xFF4A433C),
                Color(0xFF8FC6F2),
                Color(0xFF1A1A1A),
                Color(0xFF3FBF8F),
            ),
            gearDy = -9,
            faceDy = -3,
            swimLift = 0,
            shadowWidth = 19,
            head = "R69KP72KR79Ma72KO81KP83MS83LV87Mc81KN91KO93MR95LW97Md91KNA1KOAFMdA1KOB1KPBDMcB1KPC1KQCBMbC1KKD3K" +
                "QDBKfD3KJE1KKE2LME1SNE1KeE1KfE2LhE1SiE1KJF1KKF1LLF1BMF1SNF1KTF5KeF1KfF1LgF1BhF1SiF1KJG1KKG1LLG1B" +
                "MG1SNG1KRG2KTG4LXG1SYG2KeG1KfG1LgG1BhG1SiG1KJH1KKH1LLH1BMH1SNH1KQH1KRH3LUH4BYH1LZH1SaH1KeH1KfH1L" +
                "gH1BhH1SiH1KJI1KKI1LLI1BMI1SNI1KPI1KQI2LSI8BaI1SbI1KeI1KfI1LgI1BhI1SiI1KJJ1KKJ3SNJ1KPJ1KQJ1LRJ1B" +
                "UJ2BYJ2BaJ1SbJ1KeJ1KfJ3SiJ1KJK7KQK1LRK1BUK2BYK2BaK1SbK7KIL1KJL1SKL7LRLABbL5LgL2SiL1KJM1KKMABWMAB" +
                "gM1ShM1KJN1KKN1SLNKBfN2ShN1KKO1KLO1SMOIBeO2SgO1KLP1KMPIBeP1SfP1KLQ1KMQ1SNQGBdQ2SfQ1KMR1KNRGBdR1S" +
                "eR1KMS1KNS1SOSEBcS2SeS1KNT1KOT4BST6SYT4BcT1SdT1KUU3K",
            brow = "",
            eye = "SJ1ETJ1WWJ1EXJ1WSK2EWK2E",
            smile = "UM2K",
            legLeft = "NU1KOU5DTU1KNV1KOV5DTV1KNW1KOW5DTW1KNX1KOX5MTX1KOY5K",
            legRight = "XU1KYU5DdU1KXV1KYV5DdV1KXW1KYW5DdW1KXX1KYX5MdX1KYY5K",
        ),
    )
