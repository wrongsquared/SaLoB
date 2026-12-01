package com.salob.proto.common;

/**
 * Kafka topic names shared by producer and consumers. One topic per domain
 * event, each with a matching dead-letter topic.
 */
public final class KafkaTopics {

	public static final String WTF_ENTRY_CREATED = "wtf.entry.created";
	public static final String WTF_VOTE_CAST = "wtf.vote.cast";
	public static final String WTF_FLAG_RAISED = "wtf.flag.raised";

	public static final String DLQ_SUFFIX = ".dlq";

	public static final String GROUP_USER_SERVICE = "user-service-wtf";
	public static final String GROUP_FOOD_SERVICE = "food-service-wtf";

	private KafkaTopics() {
	}
}
