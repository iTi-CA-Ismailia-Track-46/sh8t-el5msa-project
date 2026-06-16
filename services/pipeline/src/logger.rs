use serde_json::{Map, Value};
use time::{OffsetDateTime, format_description::well_known::Rfc3339};
use tracing::{Event, Subscriber, field::Visit};
use tracing_subscriber::{
    EnvFilter, fmt,
    fmt::{
        FmtContext, FormatEvent, FormatFields,
        format::{FmtSpan, JsonFields, Writer},
    },
    registry::LookupSpan,
};

pub fn initialize_logger(log_format: &str, env_filter: EnvFilter) {
    if log_format == "pretty" {
        fmt()
            .with_env_filter(env_filter)
            .with_target(true)
            .with_file(true)
            .with_line_number(true)
            .with_thread_ids(true)
            .with_thread_names(true)
            .with_span_events(FmtSpan::NEW | FmtSpan::CLOSE)
            .pretty()
            .init();
    } else {
        fmt()
            .with_env_filter(env_filter)
            .fmt_fields(JsonFields::new())
            .with_span_events(FmtSpan::NEW | FmtSpan::CLOSE)
            .event_format(LogstashEventFormatter)
            .init();
    }
}

#[derive(Default)]
struct JsonValueVisitor {
    values: Map<String, Value>,
}

impl Visit for JsonValueVisitor {
    fn record_bool(&mut self, field: &tracing::field::Field, value: bool) {
        self.values
            .insert(field.name().to_string(), Value::Bool(value));
    }

    fn record_i64(&mut self, field: &tracing::field::Field, value: i64) {
        self.values
            .insert(field.name().to_string(), Value::Number(value.into()));
    }

    fn record_u64(&mut self, field: &tracing::field::Field, value: u64) {
        self.values
            .insert(field.name().to_string(), Value::Number(value.into()));
    }

    fn record_str(&mut self, field: &tracing::field::Field, value: &str) {
        self.values
            .insert(field.name().to_string(), Value::String(value.to_string()));
    }

    fn record_f64(&mut self, field: &tracing::field::Field, value: f64) {
        if let Some(number) = serde_json::Number::from_f64(value) {
            self.values
                .insert(field.name().to_string(), Value::Number(number));
        } else {
            self.values
                .insert(field.name().to_string(), Value::String(value.to_string()));
        }
    }

    fn record_error(
        &mut self,
        field: &tracing::field::Field,
        value: &(dyn std::error::Error + 'static),
    ) {
        self.values
            .insert(field.name().to_string(), Value::String(value.to_string()));
    }

    fn record_debug(&mut self, field: &tracing::field::Field, value: &dyn std::fmt::Debug) {
        self.values.insert(
            field.name().to_string(),
            Value::String(format!("{value:?}")),
        );
    }
}

struct LogstashEventFormatter;

impl<S, N> FormatEvent<S, N> for LogstashEventFormatter
where
    S: Subscriber + for<'span> LookupSpan<'span>,
    N: for<'writer> FormatFields<'writer> + 'static,
{
    fn format_event(
        &self,
        _ctx: &FmtContext<'_, S, N>,
        mut writer: Writer<'_>,
        event: &Event<'_>,
    ) -> std::fmt::Result {
        let metadata = event.metadata();
        let mut visitor = JsonValueVisitor::default();
        event.record(&mut visitor);

        let mut payload = Map::new();
        let timestamp = OffsetDateTime::now_utc()
            .format(&Rfc3339)
            .map_err(|_| std::fmt::Error)?;

        payload.insert("@timestamp".to_string(), Value::String(timestamp));
        payload.insert("@version".to_string(), Value::String("1".to_string()));
        payload.insert(
            "level".to_string(),
            Value::String(metadata.level().to_string()),
        );
        payload.insert("service".to_string(), Value::String("pipeline".to_string()));
        payload.insert(
            "target".to_string(),
            Value::String(metadata.target().to_string()),
        );

        let message = visitor
            .values
            .remove("message")
            .unwrap_or(Value::String(metadata.name().to_string()));
        payload.insert("message".to_string(), message);

        for (key, value) in visitor.values {
            payload.insert(key, value);
        }

        let line = serde_json::to_string(&payload).map_err(|_| std::fmt::Error)?;
        writeln!(writer, "{line}")
    }
}
