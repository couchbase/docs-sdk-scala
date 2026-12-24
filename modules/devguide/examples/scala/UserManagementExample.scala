/*
 * Copyright (c) 2026 Couchbase, Inc.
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

// tag::imports[]
import com.couchbase.client.scala.Cluster
import com.couchbase.client.scala.json.JsonObject
import com.couchbase.client.scala.manager.user.{Role, User}

import scala.util.{Failure, Success}
// end::imports[]

object UserManagementExample {
  def createUser(cluster: Cluster): Unit = {
    println("[create-user]")
    // tag::create-user[]
    val user = User("cbtestuser")
      .password("cbtestpassword")
      .displayName("Constance Lambert")
      .roles(
        // Roles required for reading data from the bucket
        new Role("data_reader", Some("travel-sample")),
        new Role("query_select", Some("travel-sample")),
        // Role required for writing data to the bucket
        new Role("data_writer", Some("travel-sample"))
      )

    cluster.users.upsertUser(user) match {
      case Success(_)   => println("Created user")
      case Failure(err) => println(s"Failed to create user: $err")
    }
    // end::create-user[]
  }

  def listUsers(cluster: Cluster): Unit = {
    println("[list-users]")
    // tag::list-users[]
    cluster.users.getAllUsers() match {
      case Success(users) =>
        users.foreach { user =>
          println(s"User: ${user.username}, display name: ${user.displayName}")
          user.effectiveRoles.foreach { roleAndOrigins =>
            val role = roleAndOrigins.role
            println(s"  User has the role: ${role.name}, on bucket: ${role.bucket.getOrElse("none")}")
          }
        }
      case Failure(err) => println(s"Failed to list users: $err")
    }
    // end::list-users[]
  }

  def useNewUser(): Unit = {
    println("[use-new-user]")
    // tag::use-new-user[]
    Cluster.connect("couchbase://localhost", "cbtestuser", "cbtestpassword") match {
      case Success(userCluster) =>
        val collection = userCluster.bucket("travel-sample").scope("inventory").collection("airline")

        val airline = JsonObject(
          "id"       -> 11,
          "type"     -> "airline",
          "name"     -> "40-Mile Air",
          "iata"     -> "Q5",
          "icao"     -> "MLA",
          "callsign" -> "MILE-AIR"
        )

        val result = for {
          _       <- collection.upsert("airline_11", airline)
          doc     <- collection.get("airline_11")
          content <- doc.contentAs[JsonObject]
          query   <- userCluster.query("SELECT * FROM `travel-sample`.inventory.airline LIMIT 5")
          rows    <- query.rowsAs[JsonObject]
        } yield (content, rows)

        result match {
          case Success((content, rows)) =>
            println(s"Document: $content")
            rows.foreach(row => println(s"Row: $row"))
          case Failure(err) => println(s"Failed to access data: $err")
        }

        userCluster.disconnect()

      case Failure(err) => println(s"Failed to connect: $err")
    }
    // end::use-new-user[]
  }

  def changePassword(): Unit = {
    println("[change-password]")
    // tag::change-password[]
    val newPassword = "cbtestnewpassword"

    val result = for {
      userCluster <- Cluster.connect("couchbase://localhost", "cbtestuser", "cbtestpassword")
      _           <- userCluster.users.changePassword(newPassword)
      _           = userCluster.disconnect()
      // Connect again with the new password.
      newCluster  <- Cluster.connect("couchbase://localhost", "cbtestuser", newPassword)
    } yield newCluster

    result match {
      case Success(newCluster) =>
        println("Changed the password")
        newCluster.disconnect()
      case Failure(err) => println(s"Failed to change the password: $err")
    }
    // end::change-password[]
  }

  def main(args: Array[String]): Unit = {
    val cluster = Cluster.connect("couchbase://localhost", "Administrator", "password").get

    createUser(cluster)
    listUsers(cluster)
    useNewUser()
    changePassword()

    cluster.users.dropUser("cbtestuser").get
    cluster.disconnect()
  }
}
