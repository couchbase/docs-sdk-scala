// tag::imports[]

import com.couchbase.client.metrics.opentelemetry.OpenTelemetryMeter
import com.couchbase.client.scala.env.{ClusterEnvironment, LoggingMeterConfig}
import com.couchbase.client.scala.{Cluster, ClusterOptions}
import io.micrometer.core.instrument.{Meter, MeterRegistry}
import io.micrometer.core.instrument.config.MeterFilter
import io.micrometer.core.instrument.distribution.DistributionStatisticConfig
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.opentelemetry.api.GlobalOpenTelemetry

import scala.concurrent.duration._
import scala.util.Try
// end::imports[]

object Metrics {
  {
    // tag::metrics-enable[]
    val config: Try[ClusterEnvironment] = ClusterEnvironment.builder
      .loggingMeterConfig(LoggingMeterConfig()
        .enabled(true))
      .build

    val cluster: Try[Cluster] = config.flatMap(c =>
      Cluster.connect("localhost", ClusterOptions
        .create("username", "password")
        .environment(c)))
    // end::metrics-enable[]
  }


  {
    // tag::metrics-enable-custom[]
    val config: Try[ClusterEnvironment] = ClusterEnvironment.builder
      .loggingMeterConfig(LoggingMeterConfig()
        .enabled(true)
        .emitInterval(10.minutes))
      .build
    // end::metrics-enable-custom[]
  }

  {
    // tag::metrics-otel[]
    val config: Try[ClusterEnvironment] = ClusterEnvironment.builder
      .meter(OpenTelemetryMeter.wrap(GlobalOpenTelemetry.get()))
      .build
    // end::metrics-otel[]
  }

  {
    val meterRegistry: MeterRegistry = new SimpleMeterRegistry()

    // tag::metrics-micrometer-histogram[]
    meterRegistry.config().meterFilter(new MeterFilter {
      override def configure(id: Meter.Id, config: DistributionStatisticConfig): DistributionStatisticConfig = {
        if (id.getName == "db.couchbase.operations") {
          DistributionStatisticConfig.builder()
            .serviceLevelObjectives(
              100000.0,       // 100 microseconds
              250000.0,
              500000.0,
              1000000.0,      // 1 millisecond
              10000000.0,
              100000000.0,
              1000000000.0,   // 1 second
              10000000000.0)
            .build()
            .merge(config)
        } else {
          config
        }
      }
    })
    // end::metrics-micrometer-histogram[]
  }

}
