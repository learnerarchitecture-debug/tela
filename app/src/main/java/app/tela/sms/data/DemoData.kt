package app.tela.sms.data

/**
 * English-language, India-first sample inbox for the preview build.
 * Every incoming message is classified by [ShieldEngine] at build time so the
 * inbox, Shield insights and reason chips all reflect the real rule engine.
 */
object DemoData {

    fun buildDemoConversations(): List<Conversation> = listOf(
        priya(),
        quickPay(),
        bharatBank(),
        quickShip(),
        fraudSender(),
        teleDeal(),
        irctc(),
        kalakart(),
    )

    private fun incoming(
        id: String,
        sender: String,
        body: String,
        time: String,
        isContact: Boolean = false,
        unread: Boolean = false,
    ): Message {
        val verdict = ShieldEngine.classify(sender, body, isContact)
        return Message(
            id = id,
            body = body,
            timeLabel = time,
            isOutgoing = false,
            category = verdict.category,
            flagReason = if (verdict.isFlagged) verdict.reasons.joinToString(" • ") else null,
            isUnread = unread,
        )
    }

    private fun thread(
        id: String,
        name: String,
        address: String,
        avatarColorIndex: Int,
        simLabel: String,
        messages: List<Message>,
        isPinned: Boolean = false,
        unreadCount: Int = 0,
    ): Conversation = Conversation(
        id = id,
        name = name,
        address = address,
        avatarColorIndex = avatarColorIndex,
        category = dominantCategory(messages),
        messages = messages,
        unreadCount = unreadCount,
        isPinned = isPinned,
        simLabel = simLabel,
        categoryReason = messages.firstOrNull { it.flagReason != null }?.flagReason,
    )

    private fun priya(): Conversation = thread(
        id = "priya",
        name = "Priya Sharma",
        address = "+91 98765 43210",
        avatarColorIndex = 4,
        simLabel = "Jio • SIM 1",
        isPinned = true,
        unreadCount = 1,
        messages = listOf(
            incoming("priya-1", "+91 98765 43210", "Are we still on for dinner at 8? There's a new place near Indiranagar.", "7:42 PM", isContact = true),
            Message(
                id = "priya-2",
                body = "Yes! Booked a table for four. See you there.",
                timeLabel = "7:44 PM",
                isOutgoing = true,
                category = TelaCategory.PERSONAL,
                status = DeliveryState.DELIVERED,
            ),
            incoming("priya-3", "+91 98765 43210", "Perfect. I'll bring the documents you asked for.", "7:45 PM", isContact = true, unread = true),
        ),
    )

    private fun quickPay(): Conversation = thread(
        id = "quickpay",
        name = "QuickPay",
        address = "JD-QCKPAY",
        avatarColorIndex = 1,
        simLabel = "Jio • SIM 1",
        unreadCount = 1,
        messages = listOf(
            incoming(
                "quickpay-1",
                "JD-QCKPAY",
                "482913 is your QuickPay OTP for login. Valid for 5 minutes. Never share this code with anyone.",
                "7:51 PM",
                unread = true,
            ),
        ),
    )

    private fun bharatBank(): Conversation = thread(
        id = "bharat-bank",
        name = "Bharat Bank",
        address = "JD-BNBANK",
        avatarColorIndex = 0,
        simLabel = "Jio • SIM 1",
        unreadCount = 1,
        messages = listOf(
            incoming(
                "bnb-1",
                "JD-BNBANK",
                "Your monthly account statement is ready in the Bharat Bank app.",
                "10 Dec, 9:02 AM",
            ),
            incoming(
                "bnb-2",
                "JD-BNBANK",
                "Rs 2,500.00 debited from A/c XX4821 on 18-12-26 to UPI/PRIYA. Bal Rs 48,210.35. Not you? Call 1800 000 0000.",
                "6:10 PM",
                unread = true,
            ),
        ),
    )

    private fun quickShip(): Conversation = thread(
        id = "quickship",
        name = "QuickShip",
        address = "JD-QCKSHIP",
        avatarColorIndex = 5,
        simLabel = "Airtel • SIM 2",
        unreadCount = 1,
        messages = listOf(
            incoming(
                "quickship-1",
                "JD-QCKSHIP",
                "Your parcel TELA9284 is out for delivery today between 2–6 PM. Share OTP 4471 with the delivery agent only at your door.",
                "4:05 PM",
                unread = true,
            ),
        ),
    )

    private fun fraudSender(): Conversation = thread(
        id = "fraud-9000011842",
        name = "+91 90000 11842",
        address = "+91 90000 11842",
        avatarColorIndex = 3,
        simLabel = "Jio • SIM 1",
        unreadCount = 1,
        messages = listOf(
            incoming(
                "fraud-1",
                "+91 90000 11842",
                "Dear customer, your electricity bill is overdue. Your power will be disconnected today. Update KYC immediately: http://bit.ly/kyc-update-24x7",
                "4:12 PM",
                unread = true,
            ),
        ),
    )

    private fun teleDeal(): Conversation = thread(
        id = "teledeal",
        name = "TELEDEAL",
        address = "AD-TELEDEAL",
        avatarColorIndex = 2,
        simLabel = "Jio • SIM 1",
        messages = listOf(
            incoming(
                "teledeal-1",
                "AD-TELEDEAL",
                "You have won a free DTH recharge worth Rs 499! Reply YES to claim before 6 PM today.",
                "Mon",
            ),
        ),
    )

    private fun irctc(): Conversation = thread(
        id = "irctc",
        name = "IRCTC",
        address = "JD-IRCTCS",
        avatarColorIndex = 0,
        simLabel = "Jio • SIM 1",
        messages = listOf(
            incoming(
                "irctc-1",
                "JD-IRCTCS",
                "Ticket booked: PNR 482-9103456, New Delhi → Bengaluru, 24 Dec, 06:20, Coach B3 / 27. Happy journey!",
                "Yesterday",
            ),
        ),
    )

    private fun kalakart(): Conversation = thread(
        id = "kalakart",
        name = "Kalakart",
        address = "AD-KALAKRT",
        avatarColorIndex = 2,
        simLabel = "Jio • SIM 1",
        messages = listOf(
            incoming(
                "kalakart-1",
                "AD-KALAKRT",
                "Kalakart Festive Sale: Up to 60% off on electronics and home. Offer ends midnight. Shop: https://klk.in/festive",
                "Yesterday",
            ),
        ),
    )

    /** Sample new-message threads created from the compose dialog in this preview build. */
    fun newPreviewConversation(name: String, address: String, id: String): Conversation = thread(
        id = id,
        name = name,
        address = address,
        avatarColorIndex = (id.hashCode() and 0x7fffffff) % 6,
        simLabel = "Jio • SIM 1",
        messages = emptyList(),
    )
}
