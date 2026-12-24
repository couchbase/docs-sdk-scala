/*
 * Copyright (c) 2020 Couchbase, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// #tag::imports[]
import com.couchbase.client.core.error.subdoc.PathExistsException
import com.couchbase.client.scala._
import com.couchbase.client.scala.durability.{Durability, PersistTo, ReplicateTo}
import com.couchbase.client.scala.json._
import com.couchbase.client.scala.kv.LookupInSpec._
import com.couchbase.client.scala.kv.MutateInSpec._
import com.couchbase.client.scala.kv.{LookupInResult, _}

import scala.concurrent.duration.Duration
import scala.concurrent.{Await, Future}
import scala.util.{Failure, Success, Try}
// #end::imports[]


object SubDocument {
// #tag::cluster[]
val cluster = Cluster.connect("localhost", "username", "password").get
val bucket = cluster.bucket("travel-sample")
val collection = bucket.scope("inventory").collection("hotel")
// #end::cluster[]

def getFunc() {
// #tag::get[]
val result: Try[LookupInResult] = collection.lookupIn("hotel_1368", Array(
  get("country")
))

result match {
  case Success(r)   =>
    val str: Try[String] = r.contentAs[String](0)

    str match {
      case Success(s)   => println(s"Country: ${s}") // "United Kingdom"
      case Failure(err) => println(s"Error: ${err}")
    }

  case Failure(err) => println(s"Error: ${err}")
}
// #end::get[]
}

def getFlatMap() {
// #tag::get-flatmap[]
val result: Try[String] = collection.lookupIn("hotel_1368", Array(
  get("country")
)).flatMap(result => result.contentAs[String](0))

result match {
  case Success(str) => println(s"Country: ${str}")
  case Failure(err) => println(s"Error: ${err}")
}
// #end::get-flatmap[]
}

def getForComp() {
// #tag::get-forcomp[]
val result: Try[String] = for {
  result <- collection.lookupIn("hotel_1368",
    Array(get("country")))
  str    <- result.contentAs[String](0)
} yield str

result match {
  case Success(str) => println(s"Country: ${str}")
  case Failure(err) => println(s"Error: ${err}")
}
// #end::get-forcomp[]
}

def existsFunc() {
// #tag::exists[]
val result: Try[Boolean] = collection.lookupIn("hotel_1368",
  Array(exists("geo.does_not_exist")))
  .flatMap(result => result.contentAs[Boolean](0))

result match {
  case Success(exists) => println(s"Does field exist? ${exists}}")
  case Failure(err)    => println(s"Error: ${err}")
}
// #end::exists[]
}

def combine() {
// #tag::combine[]
val result: Try[(String, Boolean)] = for {
  result   <- collection.lookupIn("hotel_1368", Array(
    get("country"),
    exists("geo.does_not_exist")))
  country  <- result.contentAs[String](0)
  exists   <- result.contentAs[Boolean](1)
} yield (country, exists)

result match {
  case Success((country, exists)) =>
    println(s"Country = ${country}, Exists = ${exists}}")
  case Failure(err)               =>
    println(s"Error: ${err}")
}
// #end::combine[]
}

def future() {
// #tag::get-future[]
val future: Future[LookupInResult] = collection.async.lookupIn("hotel_1368", Array(
  get("country")
))

// Just for example, block on the result - this is not best practice
val result: LookupInResult = Await.result(future, Duration.Inf)

result.contentAs[String](0) match {
  case Success(str) => println(s"Country: ${str}")
  case Failure(err) => println(s"Error: ${err}")
}
// #end::get-future[]
}

def reactive() {
// #tag::get-reactive[]
val mono = collection.reactive.lookupIn("hotel_1368", Array(
  get("country")
))

// Just for example, block on the result - this is not best practice
val result: LookupInResult = mono.block()

val str: Option[String] = result.contentAs[String](0).toOption

str match {
  case Some(s)   => println(s"Country: ${s}")
  case _         => println(s"Error")
}
// #end::get-reactive[]
}


def upsertFunc() {
// #tag::upsert[]
val result: Try[MutateInResult] = collection.mutateIn("hotel_1368", Array(
  upsert("email", "hotel1368@example.com")
))

result match {
  case Success(_)   => println("Success!")
  case Failure(err) => println(s"Error: ${err}")
}
// #end::upsert[]
}

def insertFunc() {
// #tag::insert[]
val result: Try[MutateInResult] = collection.mutateIn("hotel_1368", Array(
  insert("email", "hotel1368@example.com")
))

result match {
  case Success(_)                   => println("Unexpected success...")
  case Failure(err: PathExistsException) =>
    println(s"Error, path already exists")
  case Failure(err)                 => println(s"Error: ${err}")
}
// #end::insert[]
}

def multiFunc() {
// #tag::multi[]
val result = collection.mutateIn("hotel_1368", Array(
  remove("fax"),
  replace("email", "hotel1368@example.com")
))

// Note: for brevity, checking the result will be skipped in subsequent examples, but obviously is necessary in a production application.
// #end::multi[]
}


def arrayAppendFunc() {
// #tag::array-append[]
val result = collection.mutateIn("hotel_1368", Array(
  arrayAppend("public_likes", Seq("Mike Rutherford"))
))

// public_likes is now ["Georgette Rutherford V", ..., "Laila Ernser", "Mike Rutherford"]
// #end::array-append[]
}

def arrayPrependFunc() {
// #tag::array-prepend[]
val result = collection.mutateIn("hotel_1368", Array(
  arrayPrepend("public_likes", Seq("John Smith"))
))

// public_likes is now ["John Smith", "Georgette Rutherford V", ...]
// #end::array-prepend[]
}

def createAndPopulateArray() {
// #tag::array-create[]
val result = collection.upsert("my_array", JsonArray.create)
    .flatMap(r =>
      collection.mutateIn("my_array", Array(
        arrayAppend("", Seq("some element"))
      ))
    )

// the document my_array is now ["some element"]
// #end::array-create[]
}

def arrayCreate() {
// #tag::array-upsert[]
val result = collection.mutateIn("some_doc", Array(
  arrayAppend("some.array", Seq("hello world")).createPath
))
// #end::array-upsert[]
}

def arrayUnique() {
// #tag::array-unique[]
val result1 = collection.mutateIn("hotel_1368", Array(
  arrayAddUnique("public_likes", "Terry Smith")
))

// Just for demo, a production app should check the result properly
assert(result1.isSuccess)

val result2 = collection.mutateIn("hotel_1368", Array(
  arrayAddUnique("public_likes", "Terry Smith")
))

result2 match {
  case Success(_)                   => println("Unexpected success...")
  case Failure(err: PathExistsException) =>
    println(s"Error, path already exists")
  case Failure(err)                 => println(s"Error: ${err}")
}
// #end::array-unique[]
}

def arrayInsertFunc() {
// #tag::array-insert[]
val result = collection.mutateIn("some_doc", Array(
  arrayInsert("foo.bar[1]", Seq("cruel"))
))
// #end::array-insert[]
}

def arrayReplaceFunc() {
// #tag::array-replace[]
val result = collection.mutateIn("hotel_1368", Array(
  replace("public_likes[0]", "Mike Rutherford")
))
// #end::array-replace[]
}

def counterInc() {
// #tag::counter-inc[]
val result = collection.mutateIn("hotel_1368", Array(
  increment("logins", 1)
))

result match {
  case Success(r) =>
    // Counter operations return the updated count
    r.contentAs[Long](0)
      .foreach(count => println(s"After increment counter is ${count}"))
  case Failure(err)  => println(s"Error: ${err}")
}
// #end::counter-inc[]
}

def counterDec() {
// #tag::counter-dec[]
val upsertResult = collection.upsert("player432", JsonObject("gold" -> 1000))

assert (upsertResult.isSuccess)

val result = collection.mutateIn("player432", Array(
  decrement("gold", 150)
))
// #end::counter-dec[]
}

def createPath() {
// #tag::create-path[]
val result = collection.mutateIn("hotel_1368", Array(
  upsert("level_0.level_1.foo.bar.phone", JsonObject(
    "num" -> "311-555-0101",
    "ext" -> 16)).createPath
))
// #end::create-path[]
}

def concurrent() {
// #tag::concurrent[]
// Thread 1
collection.mutateIn("hotel_1368", Array(
  arrayAppend("public_likes", Seq("Ann Smith"))
))

// Thread 2
collection.mutateIn("hotel_1368", Array(
  arrayAppend("reviews", Seq(JsonObject("author" -> "Nedra Cronin", "content" -> "Very nice hotel")))
))
// #end::concurrent[]


}

def cas() {
// #tag::cas[]
val result = collection.get("player432")
  .flatMap(doc => collection.mutateIn("player432", Array(
    decrement("gold", 150)
  ), MutateInOptions().cas(doc.cas)))
  // #end::cas[]
}

  def durability() {
    // #tag::durability[]
    val result = collection.mutateIn("key", Array(
      insert("name", "andy")
    ), MutateInOptions().durability(Durability.ClientVerified(ReplicateTo.One, PersistTo.One)))
    // #end::durability[]
  }

  def syncDurability() {
    // #tag::sync-durability[]
    val result = collection.mutateIn("key", Array(
      insert("name", "andy")
    ), MutateInOptions().durability(Durability.Majority))
    // #end::sync-durability[]
  }

  def lookupInAnyReplica(collection: Collection): Unit = {
    // tag::lookup-in-any-replica[]
    val result: Try[LookupInReplicaResult] =
      collection.lookupInAnyReplica("hotel_1368", Seq(LookupInSpec.get("geo.lat")))

    result match {
      case Success(value) =>
        val str = value.contentAs[String](0)
        println(s"Latitude = ${str}")
      case Failure(exception) => println(s"Error: ${exception}")
    }
    // end::lookup-in-any-replica[]
  }

  def lookupInAllReplicas(collection: Collection): Unit = {
    // tag::lookup-in-all-replicas[]
    val results: Try[Iterable[LookupInReplicaResult]] =
      collection.lookupInAllReplicas("hotel_1368", Seq(LookupInSpec.get("geo.lat")))

    results match {
      case Success(replicas) =>
        replicas.foreach(replica => {
          val str = replica.contentAs[String](0)
          println(s"Latitude = ${str}")
        })
      case Failure(exception) => println(s"Error: ${exception}")
    }
    // end::lookup-in-all-replicas[]
  }

  def xattrWrite(): Unit = {
    // #tag::xattr-write[]
    val result: Try[MutateInResult] = collection.mutateIn("hotel_1368", Array(
      upsert("audit.reviewed_by", "jsmith").xattr.createPath
    ))

    result match {
      case Success(_)   => println("XATTR written")
      case Failure(err) => println(s"Error: ${err}")
    }
    // #end::xattr-write[]
  }

  def xattrRead(): Unit = {
    // #tag::xattr-read[]
    val result: Try[String] = collection.lookupIn("hotel_1368", Array(
      get("audit.reviewed_by").xattr
    )).flatMap(result => result.contentAs[String](0))

    result match {
      case Success(reviewer) => println(s"Reviewed by: ${reviewer}") // "jsmith"
      case Failure(err)      => println(s"Error: ${err}")
    }
    // #end::xattr-read[]
  }
}
